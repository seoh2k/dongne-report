package io.github.seoh2k.dongnereport.ingest;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import io.github.seoh2k.dongnereport.complex.KaptComplexStore;
import io.github.seoh2k.dongnereport.external.ExternalApiException;
import io.github.seoh2k.dongnereport.external.kapt.KaptInfo;
import io.github.seoh2k.dongnereport.external.kapt.KaptListItem;
import io.github.seoh2k.dongnereport.external.kapt.KaptSource;

/**
 * K-apt 단지 정보를 받아 실거래 단지에 연결한다(결정 002, 011).
 * <ol>
 *   <li>수집 지역의 시군구마다 단지 목록을 받아 코드를 넣는다.</li>
 *   <li>정보를 받은 지 ttl이 지난 단지를 오래된 순으로 최대 maxComplexesPerRun개 받는다.
 *       매일 실행해도 단지마다 ttl에 한 번만 호출하고, 처음 채울 때는 하루 한도 안에서 며칠에 나눠 받는다.</li>
 *   <li>모든 실거래 단지의 연결을 다시 계산한다.</li>
 * </ol>
 * 외부 호출이 끝난 뒤에 단지 하나씩 저장하므로 저장 트랜잭션이 외부 호출을 기다리지 않는다.
 */
@Component
public class KaptIngestJob {

    static final String JOB_NAME = "kapt";
    static final String TARGET = "region-codes";
    private static final Logger log = LoggerFactory.getLogger(KaptIngestJob.class);

    private final KaptComplexStore store;
    private final KaptSource source;
    private final IngestRunRecorder recorder;
    private final List<String> regionCodes;
    private final KaptIngestProperties properties;
    private final Clock clock;
    private final AtomicBoolean running = new AtomicBoolean(false);

    @Autowired
    public KaptIngestJob(KaptComplexStore store, KaptSource source, IngestRunRecorder recorder,
                         TradeIngestProperties tradeProperties, KaptIngestProperties properties) {
        this(store, source, recorder, tradeProperties.regionCodes(), properties, Clock.systemUTC());
    }

    KaptIngestJob(KaptComplexStore store, KaptSource source, IngestRunRecorder recorder,
                  List<String> regionCodes, KaptIngestProperties properties, Clock clock) {
        this.store = store;
        this.source = source;
        this.recorder = recorder;
        this.regionCodes = List.copyOf(regionCodes);
        this.properties = properties;
        this.clock = clock;
    }

    public Result run() {
        if (!running.compareAndSet(false, true)) {
            log.warn("단지 정보 수집이 이미 실행 중이라 이번 실행은 건너뜀");
            return new Result(0, 0, 0, 0, 0, 0);
        }
        long runId = recorder.start(JOB_NAME, TARGET);
        try {
            Result result = collect();
            recorder.succeed(runId, result.fetched());
            log.info("단지 정보 수집 완료: 목록 {}곳(실패 시군구 {}), 정보 받음 {}, 없음 {}, 실패 {}, 연결된 실거래 단지 {}",
                    result.listed(), result.failedRegions(), result.fetched(), result.missing(), result.failed(),
                    result.linkedComplexes());
            return result;
        } catch (RuntimeException e) {
            recorder.fail(runId, e.getClass().getSimpleName() + ": " + e.getMessage());
            log.error("단지 정보 수집 중단: {}", e.getMessage());
            throw e;
        } finally {
            running.set(false);
        }
    }

    private Result collect() {
        int listed = 0;
        int failedRegions = 0;
        for (String sggCode : regionCodes) {
            pause();
            List<KaptListItem> items;
            try {
                items = source.listBySigungu(sggCode);
            } catch (ExternalApiException e) {
                if (!e.isRetryable()) {
                    throw e;
                }
                failedRegions++;
                log.warn("단지 목록 조회 실패({}), 다음 실행에서 다시 시도: {}", sggCode, e.getMessage());
                continue;
            }
            List<KaptListItem> valid = items.stream().filter(KaptIngestJob::isValid).toList();
            store.upsertListed(valid);
            listed += valid.size();
        }

        Instant now = clock.instant();
        List<String> codes = store.findCodesToRefresh(
                regionCodes, now.minus(properties.ttl()), properties.maxComplexesPerRun());
        int fetched = 0;
        int missing = 0;
        int failed = 0;
        for (String code : codes) {
            pause();
            Optional<KaptInfo> info;
            try {
                info = source.fetchInfo(code);
            } catch (ExternalApiException e) {
                if (!e.isRetryable()) {
                    throw e;
                }
                failed++;
                log.warn("단지 정보 조회 실패, 다음 실행에서 다시 시도: {}", e.getMessage());
                continue;
            }
            Instant fetchedAt = clock.instant();
            if (info.isPresent() && code.equals(info.get().kaptCode())) {
                store.saveInfo(info.get(), fetchedAt);
                fetched++;
            } else {
                store.markMissing(code, fetchedAt);
                missing++;
            }
        }
        int linked = store.relinkAll();
        return new Result(listed, failedRegions, fetched, missing, failed, linked);
    }

    /** 코드와 10자리 법정동 코드가 있어야 넣는다. */
    static boolean isValid(KaptListItem item) {
        return item.kaptCode() != null && !item.kaptCode().isBlank()
                && item.name() != null && !item.name().isBlank()
                && item.bjdCode() != null && item.bjdCode().matches("\\d{10}");
    }

    private void pause() {
        Duration throttle = properties.throttle();
        if (throttle.isZero()) {
            return;
        }
        try {
            Thread.sleep(throttle.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ExternalApiException("단지 정보 수집 대기 중 중단됨", false);
        }
    }

    /**
     * @param listed          단지 목록에서 받은 단지 수
     * @param failedRegions   일시 오류로 목록을 받지 못한 시군구 수
     * @param fetched         정보를 받아 저장한 단지 수
     * @param missing         목록에는 있지만 정보가 비어 있던 단지 수
     * @param failed          일시 오류로 건너뛴 단지 수
     * @param linkedComplexes 연결된 실거래 단지 수(전체)
     */
    public record Result(int listed, int failedRegions, int fetched, int missing, int failed, int linkedComplexes) {
    }
}
