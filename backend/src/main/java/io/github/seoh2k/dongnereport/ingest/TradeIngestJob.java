package io.github.seoh2k.dongnereport.ingest;

import java.time.Duration;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import io.github.seoh2k.dongnereport.complex.ComplexGroupService;
import io.github.seoh2k.dongnereport.external.ExternalApiException;
import io.github.seoh2k.dongnereport.external.molit.RawTrade;
import io.github.seoh2k.dongnereport.external.molit.TradeSource;
import io.github.seoh2k.dongnereport.trade.MonthSaveResult;
import io.github.seoh2k.dongnereport.trade.TradeSaveService;

/**
 * 지역과 거래월마다 실거래를 받아 저장한다.
 * 한 달이 실패해도 나머지 달은 계속 진행하고, 결과는 ingest_run에 남긴다.
 */
@Component
public class TradeIngestJob {

    static final String JOB_NAME = "trade";
    private static final Logger log = LoggerFactory.getLogger(TradeIngestJob.class);
    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

    private final TradeSource tradeSource;
    private final TradeSaveService saveService;
    private final IngestRunRecorder recorder;
    private final TradeIngestProperties properties;
    private final ComplexGroupService groupService;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public TradeIngestJob(TradeSource tradeSource, TradeSaveService saveService,
                          IngestRunRecorder recorder, TradeIngestProperties properties,
                          ComplexGroupService groupService) {
        this.tradeSource = tradeSource;
        this.saveService = saveService;
        this.recorder = recorder;
        this.properties = properties;
        this.groupService = groupService;
    }

    /** 신고 지연과 해제 반영을 위해 최근 몇 달을 다시 받는다. 매일 실행한다. */
    public IngestSummary runRecent() {
        return run(monthsBack(properties.recentMonths()));
    }

    /** 처음 한 번 3년치를 받는다. */
    public IngestSummary runBackfill() {
        return run(monthsBack(properties.backfillMonths()));
    }

    public IngestSummary run(List<YearMonth> months) {
        // 매일 수집과 3년치 수집이 겹쳐 같은 달을 동시에 저장하지 않게 한다.
        if (!running.compareAndSet(false, true)) {
            log.warn("실거래 수집이 이미 실행 중이라 이번 실행은 건너뜀");
            return IngestSummary.skippedBecauseRunning();
        }
        try {
            return runAll(months);
        } finally {
            running.set(false);
        }
    }

    private IngestSummary runAll(List<YearMonth> months) {
        int targets = 0;
        int succeeded = 0;
        int failed = 0;
        int inserted = 0;
        int updated = 0;
        int skipped = 0;

        for (String regionCode : properties.regionCodes()) {
            for (YearMonth month : months) {
                targets++;
                String target = regionCode + "-" + month.toString().replace("-", "");
                long runId = recorder.start(JOB_NAME, target);
                try {
                    List<RawTrade> rawTrades = tradeSource.fetchMonth(regionCode, month);
                    MonthSaveResult result = saveService.saveMonth(rawTrades);
                    recorder.succeed(runId, result.saved());
                    succeeded++;
                    inserted += result.inserted();
                    updated += result.updated();
                    skipped += result.skipped();
                    log.info("실거래 수집 {}: 받음 {}, 추가 {}, 갱신 {}, 변화 없음 {}, 건너뜀 {}",
                            target, result.received(), result.inserted(), result.updated(),
                            result.unchanged(), result.skipped());
                } catch (ExternalApiException e) {
                    failed++;
                    recorder.fail(runId, e.getMessage());
                    log.error("실거래 수집 실패 {}: {}", target, e.getMessage());
                } catch (RuntimeException e) {
                    failed++;
                    recorder.fail(runId, e.getClass().getSimpleName() + ": " + e.getMessage());
                    log.error("실거래 저장 실패 {}", target, e);
                }
                pause(properties.throttle());
            }
        }
        // 거래가 늘거나 해제되면 묶음의 대표 건물이 바뀔 수 있다.
        if (inserted + updated > 0) {
            groupService.refreshRepresentatives();
        }
        IngestSummary summary = new IngestSummary(targets, succeeded, failed, inserted, updated, skipped);
        log.info("실거래 수집 완료: {}", summary);
        return summary;
    }

    /** 이번 달을 포함해 최근 n개월. 오래된 달부터 */
    static List<YearMonth> monthsBack(YearMonth current, int count) {
        List<YearMonth> months = new ArrayList<>(count);
        for (int i = count - 1; i >= 0; i--) {
            months.add(current.minusMonths(i));
        }
        return months;
    }

    private static List<YearMonth> monthsBack(int count) {
        return monthsBack(YearMonth.now(KOREA), count);
    }

    private static void pause(Duration duration) {
        if (duration.isZero() || duration.isNegative()) {
            return;
        }
        try {
            Thread.sleep(duration.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
