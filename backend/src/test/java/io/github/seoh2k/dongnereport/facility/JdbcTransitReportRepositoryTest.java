package io.github.seoh2k.dongnereport.facility;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import io.github.seoh2k.dongnereport.IntegrationTest;
import io.github.seoh2k.dongnereport.common.GeoPoint;

/** 역 적재(StationStore)와 교통 조회를 함께 확인한다. 좌표는 군포시 부근의 예다. */
@IntegrationTest
class JdbcTransitReportRepositoryTest {

    private static final GeoPoint ORIGIN = new GeoPoint(37.3557, 126.9466);
    private static final Instant NOW = Instant.parse("2026-11-26T00:00:00Z");

    @Autowired
    TransitReportRepository repository;

    @Autowired
    StationStore stationStore;

    @Autowired
    BusStopStore busStopStore;

    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void setUp() {
        jdbc.sql("TRUNCATE station, bus_stop RESTART IDENTITY").update();
        LocalDate base = LocalDate.of(2024, 12, 31);
        stationStore.replaceAll(List.of(
                new StationRecord("P149", "금정역", "1호선", new GeoPoint(37.3723, 126.9431), base),
                new StationRecord("443", "금정역", "4호선", new GeoPoint(37.3720, 126.9433), base),
                new StationRecord("444", "산본역", "4호선", new GeoPoint(37.3580, 126.9330), base),
                new StationRecord("445", "수리산역", "4호선", new GeoPoint(37.3500, 126.9210), base)));
    }

    @Test
    void findsStationLinesWithin2kmNearestFirst() {
        List<TransitReportRepository.StationRow> rows = repository.findStations(ORIGIN, 2000, 20);

        assertThat(rows).extracting(TransitReportRepository.StationRow::name)
                .containsExactly("산본역", "금정역", "금정역");
        assertThat(rows.get(0).distanceM()).isBetween(1200, 1260);
    }

    @Test
    void stationBaseDateComesFromFile() {
        assertThat(repository.findStationBaseDate()).contains(LocalDate.of(2024, 12, 31));
    }

    @Test
    void busStopsWithin500mExcludeOldOnes() {
        busStopStore.upsert(List.of(
                stop("S1", "가까운 정류장", 37.3560, 126.9470),
                stop("S3", "먼 정류장", 37.3650, 126.9550)), NOW);
        busStopStore.upsert(List.of(stop("S2", "오래된 정류장", 37.3559, 126.9468)),
                NOW.minusSeconds(90L * 24 * 3600));

        Instant since = NOW.minusSeconds(60L * 24 * 3600);
        List<TransitReport.Stop> stops = repository.findBusStops(ORIGIN, 500, since);

        assertThat(stops).extracting(TransitReport.Stop::name).containsExactly("가까운 정류장");
        assertThat(repository.findBusBaseDate(since)).contains(LocalDate.of(2026, 11, 26));
    }

    @Test
    void noBusStopsMeansNoBaseDate() {
        assertThat(repository.findBusBaseDate(NOW.minusSeconds(60L * 24 * 3600))).isEmpty();
    }

    private static BusStopStore.BusStop stop(String id, String name, double lat, double lng) {
        return new BusStopStore.BusStop(id, name, 31160, new GeoPoint(lat, lng));
    }
}
