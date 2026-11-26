package io.github.seoh2k.dongnereport.ingest;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import io.github.seoh2k.dongnereport.common.GeoPoint;
import io.github.seoh2k.dongnereport.external.ExternalApiException;
import io.github.seoh2k.dongnereport.external.tago.BusStopSource;
import io.github.seoh2k.dongnereport.external.tago.RawBusStop;
import io.github.seoh2k.dongnereport.facility.BusStopStore;

/**
 * 단지 묶음의 대표 좌표마다 반경 500m 안의 버스정류장을 받아 넣거나 고친다(결정 007).
 * 외부 호출이 끝난 뒤에 저장하므로 저장 트랜잭션이 외부 호출을 기다리지 않는다.
 * 한 좌표가 실패해도 나머지는 계속한다. 키 오류처럼 다시 해도 같은 오류면 바로 멈춘다.
 */
@Component
public class BusStopIngestJob {

    static final String JOB_NAME = "bus-stop";
    static final String TARGET = "complex-groups";
    private static final Logger log = LoggerFactory.getLogger(BusStopIngestJob.class);

    private final BusStopStore store;
    private final BusStopSource source;
    private final IngestRunRecorder recorder;
    private final Duration throttle;
    private final Clock clock;
    private final AtomicBoolean running = new AtomicBoolean(false);

    @Autowired
    public BusStopIngestJob(BusStopStore store, BusStopSource source, IngestRunRecorder recorder,
                            BusStopIngestProperties properties) {
        this(store, source, recorder, properties.throttle(), Clock.systemUTC());
    }

    BusStopIngestJob(BusStopStore store, BusStopSource source, IngestRunRecorder recorder,
                     Duration throttle, Clock clock) {
        this.store = store;
        this.source = source;
        this.recorder = recorder;
        this.throttle = throttle;
        this.clock = clock;
    }

    public Result run() {
        if (!running.compareAndSet(false, true)) {
            log.warn("버스정류장 수집이 이미 실행 중이라 이번 실행은 건너뜀");
            return new Result(0, 0, 0, 0);
        }
        long runId = recorder.start(JOB_NAME, TARGET);
        try {
            Result result = collect();
            recorder.succeed(runId, result.savedStops());
            log.info("버스정류장 수집 완료: 기준 좌표 {}, 실패 {}, 저장한 정류장 {}, 값 오류 {}",
                    result.origins(), result.failedOrigins(), result.savedStops(), result.invalidStops());
            return result;
        } catch (RuntimeException e) {
            recorder.fail(runId, e.getClass().getSimpleName() + ": " + e.getMessage());
            log.error("버스정류장 수집 중단: {}", e.getMessage());
            throw e;
        } finally {
            running.set(false);
        }
    }

    private Result collect() {
        List<GeoPoint> origins = store.findGroupOrigins();
        int failed = 0;
        int invalid = 0;
        // 여러 단지의 응답에 같은 정류장이 나오므로 node_id로 합친다.
        Map<String, BusStopStore.BusStop> saved = new LinkedHashMap<>();
        for (GeoPoint origin : origins) {
            pause();
            List<RawBusStop> raw;
            try {
                raw = source.fetchNear(origin);
            } catch (ExternalApiException e) {
                if (!e.isRetryable()) {
                    throw e;
                }
                failed++;
                log.warn("버스정류장 조회 실패, 다음 실행에서 다시 시도: {}", e.getMessage());
                continue;
            }
            List<BusStopStore.BusStop> valid = new ArrayList<>();
            for (RawBusStop stop : raw) {
                Optional<BusStopStore.BusStop> checked = validate(stop);
                if (checked.isPresent()) {
                    valid.add(checked.get());
                } else {
                    invalid++;
                }
            }
            store.upsert(valid, clock.instant());
            valid.forEach(stop -> saved.put(stop.nodeId(), stop));
        }
        return new Result(origins.size(), failed, saved.size(), invalid);
    }

    /** 정류장 ID, 이름, 국내 범위의 좌표가 모두 있어야 저장한다. */
    static Optional<BusStopStore.BusStop> validate(RawBusStop stop) {
        if (stop.nodeId() == null || stop.nodeId().isBlank() || stop.name() == null || stop.name().isBlank()) {
            return Optional.empty();
        }
        GeoPoint point;
        try {
            point = new GeoPoint(Double.parseDouble(stop.lat()), Double.parseDouble(stop.lng()));
        } catch (NullPointerException | NumberFormatException e) {
            return Optional.empty();
        }
        if (!point.withinKorea()) {
            return Optional.empty();
        }
        Integer cityCode;
        try {
            cityCode = stop.cityCode() == null || stop.cityCode().isBlank() ? null : Integer.valueOf(stop.cityCode());
        } catch (NumberFormatException e) {
            cityCode = null;
        }
        return Optional.of(new BusStopStore.BusStop(stop.nodeId().trim(), stop.name().trim(), cityCode, point));
    }

    private void pause() {
        if (throttle.isZero()) {
            return;
        }
        try {
            Thread.sleep(throttle.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ExternalApiException("버스정류장 수집 대기 중 중단됨", false);
        }
    }

    /**
     * @param origins       조회한 기준 좌표 수
     * @param failedOrigins 일시 오류로 건너뛴 기준 좌표 수
     * @param savedStops    넣거나 고친 정류장 수(중복 제외)
     * @param invalidStops  ID, 이름, 좌표가 없거나 잘못되어 뺀 응답 건수
     */
    public record Result(int origins, int failedOrigins, int savedStops, int invalidStops) {
    }
}
