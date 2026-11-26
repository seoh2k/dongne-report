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

import io.github.seoh2k.dongnereport.common.GeoPoint;
import io.github.seoh2k.dongnereport.complex.ComplexLocationStore;
import io.github.seoh2k.dongnereport.external.ExternalApiException;
import io.github.seoh2k.dongnereport.external.geocode.Geocoder;

/**
 * 좌표가 없거나 만료된 건물의 주소를 좌표로 바꿔 저장한다(결정 003, 006).
 * 외부 호출은 저장과 분리되어 있다. 호출이 끝난 뒤 문장 하나로 저장하므로 긴 트랜잭션이 생기지 않는다.
 * 한 건물이 실패해도 나머지는 계속한다. 다만 키 오류처럼 다시 해도 같은 오류면 바로 멈춘다.
 */
@Component
public class LocationRefreshJob {

    static final String JOB_NAME = "location";
    static final String TARGET = "complex";
    private static final Logger log = LoggerFactory.getLogger(LocationRefreshJob.class);

    private final ComplexLocationStore store;
    private final Geocoder geocoder;
    private final IngestRunRecorder recorder;
    private final LocationRefreshProperties properties;
    private final Clock clock;
    private final AtomicBoolean running = new AtomicBoolean(false);

    @Autowired
    public LocationRefreshJob(ComplexLocationStore store, Geocoder geocoder, IngestRunRecorder recorder,
                              LocationRefreshProperties properties) {
        this(store, geocoder, recorder, properties, Clock.systemUTC());
    }

    LocationRefreshJob(ComplexLocationStore store, Geocoder geocoder, IngestRunRecorder recorder,
                       LocationRefreshProperties properties, Clock clock) {
        this.store = store;
        this.geocoder = geocoder;
        this.recorder = recorder;
        this.properties = properties;
        this.clock = clock;
    }

    public Result run() {
        if (!running.compareAndSet(false, true)) {
            log.warn("좌표 갱신이 이미 실행 중이라 이번 실행은 건너뜀");
            return new Result(0, 0, 0, 0);
        }
        long runId = recorder.start(JOB_NAME, TARGET);
        try {
            Result result = refreshAll();
            recorder.succeed(runId, result.saved());
            log.info("좌표 갱신 완료: 대상 {}, 저장 {}, 주소 없음 {}, 실패 {}",
                    result.targets(), result.saved(), result.notFound(), result.failed());
            return result;
        } catch (ExternalApiException e) {
            recorder.fail(runId, e.getMessage());
            log.error("좌표 갱신 중단: {}", e.getMessage());
            throw e;
        } catch (RuntimeException e) {
            recorder.fail(runId, e.getClass().getSimpleName() + ": " + e.getMessage());
            log.error("좌표 갱신 실패", e);
            throw e;
        } finally {
            running.set(false);
        }
    }

    private Result refreshAll() {
        List<ComplexLocationStore.Target> targets = store.findTargets(clock.instant());
        int saved = 0;
        int notFound = 0;
        int failed = 0;
        for (ComplexLocationStore.Target target : targets) {
            if (!target.regionKnown()) {
                log.warn("시군구 이름을 몰라 좌표 변환을 건너뜀: complexId={}", target.complexId());
                failed++;
                continue;
            }
            try {
                if (refreshOne(target)) {
                    saved++;
                } else {
                    notFound++;
                    log.warn("주소로 좌표를 찾지 못함: complexId={}", target.complexId());
                }
            } catch (ExternalApiException e) {
                if (!e.isRetryable()) {
                    // 키 오류나 응답 형식 오류는 다음 건물도 똑같이 실패하므로 멈춘다.
                    throw e;
                }
                failed++;
                log.warn("좌표 변환 실패, 다음 실행에서 다시 시도: complexId={} {}", target.complexId(), e.getMessage());
            }
        }
        return new Result(targets.size(), saved, notFound, failed);
    }

    /** 도로명을 먼저 시도하고 찾지 못하면 지번으로 시도한다. 저장했으면 true */
    private boolean refreshOne(ComplexLocationStore.Target target) {
        for (String address : target.addressCandidates()) {
            pause();
            Optional<GeoPoint> point = geocoder.geocode(address);
            if (point.isPresent()) {
                Instant now = clock.instant();
                store.save(target.complexId(), point.get(), geocoder.source(), address,
                        now, now.plus(properties.ttl()));
                return true;
            }
        }
        return false;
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
            throw new ExternalApiException("좌표 갱신 대기 중 중단됨", false);
        }
    }

    /**
     * @param notFound 도로명과 지번 모두 찾지 못한 건물. 다음 실행에서 다시 시도한다
     * @param failed   일시 오류나 지역 이름을 몰라 건너뛴 건물
     */
    public record Result(int targets, int saved, int notFound, int failed) {
    }
}
