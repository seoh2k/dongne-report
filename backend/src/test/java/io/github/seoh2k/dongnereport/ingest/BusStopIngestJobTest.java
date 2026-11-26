package io.github.seoh2k.dongnereport.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import io.github.seoh2k.dongnereport.IntegrationTest;
import io.github.seoh2k.dongnereport.common.GeoPoint;
import io.github.seoh2k.dongnereport.complex.ComplexGroupService;
import io.github.seoh2k.dongnereport.external.ExternalApiException;
import io.github.seoh2k.dongnereport.external.tago.BusStopSource;
import io.github.seoh2k.dongnereport.external.tago.RawBusStop;
import io.github.seoh2k.dongnereport.facility.BusStopStore;

@IntegrationTest
class BusStopIngestJobTest {

    private static final Instant NOW = Instant.parse("2026-11-26T00:00:00Z");

    @Autowired
    JdbcClient jdbc;

    @Autowired
    BusStopStore store;

    @Autowired
    IngestRunRecorder recorder;

    @Autowired
    ComplexGroupService groupService;

    private final FakeSource source = new FakeSource();
    private BusStopIngestJob job;

    @BeforeEach
    void setUp() {
        jdbc.sql("TRUNCATE bus_stop, complex_location, apt_trade, complex, complex_group, ingest_run "
                + "RESTART IDENTITY CASCADE").update();
        job = new BusStopIngestJob(store, source, recorder, Duration.ZERO, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void fetchesAroundEachLocatedGroupAndMergesDuplicates() {
        locatedComplex("41410-1", "가단지", 37.3557, 126.9466);
        locatedComplex("41410-2", "나단지", 37.3600, 126.9500);
        insertComplex("41410-3", "좌표없는단지");
        groupService.regroupAll();
        source.stops = List.of(
                new RawBusStop("S1", "가 정류장", "31160", "37.356", "126.947"),
                new RawBusStop("S2", "나 정류장", "31160", "37.357", "126.948"));

        BusStopIngestJob.Result result = job.run();

        assertThat(source.requested).hasSize(2);
        assertThat(result.savedStops()).isEqualTo(2);
        assertThat(count("SELECT count(*) FROM bus_stop")).isEqualTo(2);
    }

    @Test
    void runningAgainUpdatesInsteadOfDuplicating() {
        locatedComplex("41410-1", "가단지", 37.3557, 126.9466);
        groupService.regroupAll();
        source.stops = List.of(new RawBusStop("S1", "옛 이름", "31160", "37.356", "126.947"));
        job.run();
        source.stops = List.of(new RawBusStop("S1", "새 이름", "31160", "37.356", "126.947"));

        job.run();

        assertThat(count("SELECT count(*) FROM bus_stop")).isEqualTo(1);
        assertThat(jdbc.sql("SELECT name FROM bus_stop").query(String.class).single()).isEqualTo("새 이름");
    }

    @Test
    void skipsInvalidStops() {
        locatedComplex("41410-1", "가단지", 37.3557, 126.9466);
        groupService.regroupAll();
        source.stops = List.of(
                new RawBusStop("", "아이디 없음", "31160", "37.356", "126.947"),
                new RawBusStop("S2", "좌표 없음", "31160", "", ""),
                new RawBusStop("S3", "정상", "", "37.356", "126.947"));

        BusStopIngestJob.Result result = job.run();

        assertThat(result.invalidStops()).isEqualTo(2);
        assertThat(result.savedStops()).isEqualTo(1);
    }

    @Test
    void stopsOnNonRetryableError() {
        locatedComplex("41410-1", "가단지", 37.3557, 126.9466);
        groupService.regroupAll();
        source.error = new ExternalApiException("버스정류장 API 오류: SERVICE ERROR (코드 30)", false);

        assertThatThrownBy(() -> job.run()).isInstanceOf(ExternalApiException.class);
        assertThat(jdbc.sql("SELECT status FROM ingest_run WHERE job_name = 'bus-stop'").query(String.class).single())
                .isEqualTo("FAILED");
    }

    private void locatedComplex(String aptSeq, String name, double lat, double lng) {
        long id = insertComplex(aptSeq, name);
        jdbc.sql("""
                        INSERT INTO complex_location (complex_id, location, source, address_used, expires_at)
                        VALUES (:id, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography, 'TEST', '주소',
                                now() + interval '30 days')
                        """)
                .param("id", id).param("lat", lat).param("lng", lng).update();
    }

    private long insertComplex(String aptSeq, String name) {
        return jdbc.sql("""
                        INSERT INTO complex (apt_seq, name, sgg_code, umd_name)
                        VALUES (:aptSeq, :name, '41410', '산본동')
                        RETURNING id
                        """)
                .param("aptSeq", aptSeq).param("name", name).query(Long.class).single();
    }

    private int count(String sql) {
        return jdbc.sql(sql).query(Integer.class).single();
    }

    private static class FakeSource implements BusStopSource {
        List<RawBusStop> stops = List.of();
        final List<GeoPoint> requested = new ArrayList<>();
        ExternalApiException error;

        @Override
        public List<RawBusStop> fetchNear(GeoPoint point) {
            requested.add(point);
            if (error != null) {
                throw error;
            }
            return stops;
        }
    }
}
