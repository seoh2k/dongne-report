package io.github.seoh2k.dongnereport.facility;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import io.github.seoh2k.dongnereport.IntegrationTest;
import io.github.seoh2k.dongnereport.common.GeoPoint;

@IntegrationTest
class SeoulBusStopStoreTest {

    static final GeoPoint JONGNO = new GeoPoint(37.5700, 126.9880);

    @Autowired
    BusStopStore store;

    @Autowired
    TransitReportRepository transit;

    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void clean() {
        jdbc.sql("UPDATE complex_group SET representative_complex_id = NULL").update();
        jdbc.sql("TRUNCATE bus_stop, complex_location, apt_trade, complex, complex_group RESTART IDENTITY CASCADE")
                .update();
    }

    @Test
    void replacingSeoulFileKeepsTagoStops() {
        store.upsert(List.of(new BusStopStore.BusStop("GGB1", "경기 정류장", 31160, new GeoPoint(37.36, 126.93))),
                Instant.now());
        store.replaceSeoulFile(List.of(stop("1", "옛 정류장")), LocalDate.of(2019, 7, 10));

        int saved = store.replaceSeoulFile(List.of(stop("2", "새 정류장"), stop("3", "또 다른 정류장")),
                LocalDate.of(2020, 12, 31));

        assertThat(saved).isEqualTo(2);
        assertThat(jdbc.sql("SELECT node_id FROM bus_stop ORDER BY node_id").query(String.class).list())
                .containsExactly("GGB1", "SEOUL-2", "SEOUL-3");
    }

    @Test
    void seoulFileStopsAreNotDroppedAfterSixtyDaysAndUseFileBaseDate() {
        store.replaceSeoulFile(List.of(stop("1", "종로2가사거리")), LocalDate.of(2020, 12, 31));
        // 파일을 넣은 지 오래되어도 남아야 한다.
        jdbc.sql("UPDATE bus_stop SET fetched_at = now() - INTERVAL '400 days'").update();
        Instant since = Instant.now().minus(60, ChronoUnit.DAYS);

        assertThat(transit.findBusStops(JONGNO, 500, since)).extracting(TransitReport.Stop::name)
                .containsExactly("종로2가사거리");
        assertThat(transit.findBusBaseDateNear(JONGNO, 500, since)).contains(LocalDate.of(2020, 12, 31));
    }

    @Test
    void tagoOriginsSkipSeoulGroups() {
        long seoul = complexWithLocation("11680-1", "11680", 37.50, 127.05);
        long gyeonggi = complexWithLocation("41410-1", "41410", 37.36, 126.93);
        assertThat(seoul).isPositive();
        assertThat(gyeonggi).isPositive();

        assertThat(store.findGroupOrigins()).extracting(GeoPoint::lat).containsExactly(37.36);
    }

    private static SeoulBusStopCsvReader.SeoulBusStop stop(String id, String name) {
        return new SeoulBusStopCsvReader.SeoulBusStop(id, name, new GeoPoint(37.5698, 126.9877));
    }

    private long complexWithLocation(String aptSeq, String sgg, double lat, double lng) {
        long id = jdbc.sql("""
                        INSERT INTO complex (apt_seq, name, sgg_code, umd_name) VALUES (:aptSeq, :aptSeq, :sgg, '동')
                        RETURNING id
                        """).param("aptSeq", aptSeq).param("sgg", sgg).query(Long.class).single();
        long groupId = jdbc.sql("""
                        INSERT INTO complex_group (sgg_code, umd_name, group_key, name, representative_complex_id)
                        VALUES (:sgg, '동', :aptSeq, :aptSeq, :id) RETURNING id
                        """).param("sgg", sgg).param("aptSeq", aptSeq).param("id", id).query(Long.class).single();
        jdbc.sql("UPDATE complex SET group_id = :g WHERE id = :id").param("g", groupId).param("id", id).update();
        jdbc.sql("""
                        INSERT INTO complex_location (complex_id, location, source, address_used, expires_at)
                        VALUES (:id, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography, 'TEST', '주소',
                                now() + INTERVAL '30 days')
                        """).param("id", id).param("lat", lat).param("lng", lng).update();
        return id;
    }
}
