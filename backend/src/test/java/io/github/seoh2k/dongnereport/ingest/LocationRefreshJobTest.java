package io.github.seoh2k.dongnereport.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import io.github.seoh2k.dongnereport.IntegrationTest;
import io.github.seoh2k.dongnereport.common.GeoPoint;
import io.github.seoh2k.dongnereport.complex.ComplexLocationStore;
import io.github.seoh2k.dongnereport.external.ExternalApiException;
import io.github.seoh2k.dongnereport.external.geocode.Geocoder;

@IntegrationTest
class LocationRefreshJobTest {

    private static final Instant NOW = Instant.parse("2026-11-26T00:00:00Z");

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ComplexLocationStore store;

    @Autowired
    IngestRunRecorder recorder;

    private final FakeGeocoder geocoder = new FakeGeocoder();
    private LocationRefreshJob job;

    @BeforeEach
    void setUp() {
        jdbc.sql("TRUNCATE complex_location, apt_trade, complex, complex_group, ingest_run RESTART IDENTITY CASCADE")
                .update();
        job = new LocationRefreshJob(store, geocoder, recorder,
                new LocationRefreshProperties(Duration.ofDays(30), Duration.ZERO),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void usesRoadAddressFirst() {
        long id = insertComplex("41410-1", "산본동", "1150", "금산로 91");
        geocoder.answers.put("경기도 군포시 금산로 91", new GeoPoint(37.3693, 126.9369));

        LocationRefreshJob.Result result = job.run();

        assertThat(result.saved()).isEqualTo(1);
        assertThat(geocoder.requested).containsExactly("경기도 군포시 금산로 91");
        assertThat(addressUsed(id)).isEqualTo("경기도 군포시 금산로 91");
        assertThat(expiresAt(id)).isEqualTo(NOW.plus(Duration.ofDays(30)));
    }

    @Test
    void fallsBackToJibunWhenRoadIsNotFound() {
        long id = insertComplex("41410-1", "산본동", "1150", "금산로 91");
        geocoder.answers.put("경기도 군포시 산본동 1150", new GeoPoint(37.3690, 126.9365));

        job.run();

        assertThat(geocoder.requested).containsExactly("경기도 군포시 금산로 91", "경기도 군포시 산본동 1150");
        assertThat(addressUsed(id)).isEqualTo("경기도 군포시 산본동 1150");
    }

    @Test
    void usesJibunWhenThereIsNoRoadAddress() {
        insertComplex("41410-1", "금정동", "875", null);
        geocoder.answers.put("경기도 군포시 금정동 875", new GeoPoint(37.37, 126.94));

        assertThat(job.run().saved()).isEqualTo(1);
        assertThat(geocoder.requested).containsExactly("경기도 군포시 금정동 875");
    }

    @Test
    void notFoundIsCountedAndRetriedNextRun() {
        insertComplex("41410-1", "산본동", "1150", "금산로 91");

        LocationRefreshJob.Result result = job.run();

        assertThat(result.notFound()).isEqualTo(1);
        assertThat(store.findTargets(NOW)).hasSize(1);
    }

    @Test
    void doesNotCallAgainBeforeExpiryAndRunningTwiceKeepsOneRow() {
        insertComplex("41410-1", "산본동", "1150", "금산로 91");
        geocoder.answers.put("경기도 군포시 금산로 91", new GeoPoint(37.3693, 126.9369));

        job.run();
        geocoder.requested.clear();
        LocationRefreshJob.Result second = job.run();

        assertThat(second.targets()).isZero();
        assertThat(geocoder.requested).isEmpty();
        assertThat(countLocations()).isEqualTo(1);
    }

    @Test
    void expiredLocationIsRefreshed() {
        long id = insertComplex("41410-1", "산본동", "1150", "금산로 91");
        geocoder.answers.put("경기도 군포시 금산로 91", new GeoPoint(37.3693, 126.9369));
        job.run();
        LocationRefreshJob later = new LocationRefreshJob(store, geocoder, recorder,
                new LocationRefreshProperties(Duration.ofDays(30), Duration.ZERO),
                Clock.fixed(NOW.plus(Duration.ofDays(31)), ZoneOffset.UTC));
        geocoder.answers.put("경기도 군포시 금산로 91", new GeoPoint(37.3700, 126.9370));

        assertThat(later.run().saved()).isEqualTo(1);
        assertThat(countLocations()).isEqualTo(1);
        assertThat(expiresAt(id)).isEqualTo(NOW.plus(Duration.ofDays(61)));
    }

    @Test
    void stopsOnNonRetryableErrorAndRecordsFailure() {
        insertComplex("41410-1", "산본동", "1150", "금산로 91");
        insertComplex("41410-2", "산본동", "1151", "금산로 93");
        geocoder.error = new ExternalApiException("카카오 API HTTP 오류: 401", false);

        assertThatThrownBy(() -> job.run()).isInstanceOf(ExternalApiException.class);

        assertThat(geocoder.requested).hasSize(1);
        assertThat(lastRunStatus()).isEqualTo("FAILED");
    }

    @Test
    void retryableErrorSkipsOnlyThatBuilding() {
        insertComplex("41410-1", "산본동", "1150", "금산로 91");
        geocoder.error = new ExternalApiException("카카오 API HTTP 오류: 503", true);

        LocationRefreshJob.Result result = job.run();

        assertThat(result.failed()).isEqualTo(1);
        assertThat(lastRunStatus()).isEqualTo("SUCCESS");
    }

    @Test
    void skipsUnknownRegion() {
        insertComplex("11110-1", "청운동", "1", "자하문로 1", "11110");

        LocationRefreshJob.Result result = job.run();

        assertThat(result.failed()).isEqualTo(1);
        assertThat(geocoder.requested).isEmpty();
    }

    private long insertComplex(String aptSeq, String umd, String jibun, String road) {
        return insertComplex(aptSeq, umd, jibun, road, "41410");
    }

    private long insertComplex(String aptSeq, String umd, String jibun, String road, String sgg) {
        return jdbc.sql("""
                        INSERT INTO complex (apt_seq, name, sgg_code, umd_name, jibun, road_address)
                        VALUES (:aptSeq, '테스트', :sgg, :umd, :jibun, :road)
                        RETURNING id
                        """)
                .param("aptSeq", aptSeq)
                .param("sgg", sgg)
                .param("umd", umd)
                .param("jibun", jibun)
                .param("road", road)
                .query(Long.class)
                .single();
    }

    private String addressUsed(long complexId) {
        return jdbc.sql("SELECT address_used FROM complex_location WHERE complex_id = :id")
                .param("id", complexId).query(String.class).single();
    }

    private Instant expiresAt(long complexId) {
        return jdbc.sql("SELECT expires_at FROM complex_location WHERE complex_id = :id")
                .param("id", complexId)
                .query((rs, n) -> rs.getTimestamp(1).toInstant())
                .single();
    }

    private int countLocations() {
        return jdbc.sql("SELECT count(*) FROM complex_location").query(Integer.class).single();
    }

    private String lastRunStatus() {
        return jdbc.sql("SELECT status FROM ingest_run WHERE job_name = 'location' ORDER BY id DESC LIMIT 1")
                .query(String.class).single();
    }

    private static class FakeGeocoder implements Geocoder {
        final Map<String, GeoPoint> answers = new HashMap<>();
        final List<String> requested = new ArrayList<>();
        ExternalApiException error;

        @Override
        public String source() {
            return "FAKE";
        }

        @Override
        public Optional<GeoPoint> geocode(String address) {
            requested.add(address);
            if (error != null) {
                throw error;
            }
            return Optional.ofNullable(answers.get(address));
        }
    }
}
