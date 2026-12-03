package io.github.seoh2k.dongnereport.facility;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import io.github.seoh2k.dongnereport.IntegrationTest;
import io.github.seoh2k.dongnereport.common.GeoPoint;

/** 생활시설 적재(AmenityStore)와 조회를 함께 확인한다. 좌표는 군포시 부근의 예다. */
@IntegrationTest
class JdbcAmenityReportRepositoryTest {

    private static final GeoPoint ORIGIN = new GeoPoint(37.3557, 126.9466);
    private static final LocalDate STORE_DATE = LocalDate.of(2026, 9, 30);

    @Autowired
    AmenityReportRepository repository;

    @Autowired
    AmenityStore store;

    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void setUp() {
        jdbc.sql("TRUNCATE amenity RESTART IDENTITY").update();
        store.replaceSource(AmenitySource.STORE, List.of(
                store("S1", AmenityKind.PHARMACY, "G21501", "가까운약국", 37.3560, 126.9470),     // 약 50m
                store("S2", AmenityKind.PHARMACY, "G21501", "먼약국", 37.3600, 126.9500),         // 약 560m
                store("S3", AmenityKind.CLINIC, "Q10201", "내과의원", 37.3570, 126.9480),         // 약 190m
                store("S4", AmenityKind.CLINIC, "Q10210", "치과의원", 37.3575, 126.9466),         // 약 200m
                store("S5", AmenityKind.CONVENIENCE, "G20405", "아주먼편의점", 37.3700, 126.9600))); // 2km 가까이
        store.replaceSource(AmenitySource.PARK, List.of(new AmenityRecord(AmenitySource.PARK, "P1", AmenityKind.PARK,
                "근린공원", "중앙공원", new GeoPoint(37.3580, 126.9466), 12500.0, LocalDate.of(2026, 3, 13))));
    }

    @Test
    void countsWithinRadiusByKindAndDetail() {
        List<AmenityReportRepository.CountRow> rows = repository.countWithin(ORIGIN, 500);

        assertThat(rows).containsExactlyInAnyOrder(
                new AmenityReportRepository.CountRow(AmenityKind.PHARMACY, "G21501", 1),
                new AmenityReportRepository.CountRow(AmenityKind.CLINIC, "Q10201", 1),
                new AmenityReportRepository.CountRow(AmenityKind.CLINIC, "Q10210", 1),
                new AmenityReportRepository.CountRow(AmenityKind.PARK, "근린공원", 1));
    }

    @Test
    void nearestPerKindWithinRadiusHidesStoreCode() {
        Map<AmenityKind, AmenityReport.Place> nearest = repository.findNearest(ORIGIN, 1000);

        assertThat(nearest).containsOnlyKeys(AmenityKind.PHARMACY, AmenityKind.CLINIC, AmenityKind.PARK);
        assertThat(nearest.get(AmenityKind.PHARMACY).name()).isEqualTo("가까운약국");
        assertThat(nearest.get(AmenityKind.PHARMACY).distanceM()).isBetween(40, 60);
        assertThat(nearest.get(AmenityKind.PHARMACY).detail()).isNull();
        assertThat(nearest.get(AmenityKind.CLINIC).name()).isEqualTo("내과의원");
        assertThat(nearest.get(AmenityKind.PARK).detail()).isEqualTo("근린공원");
        assertThat(nearest.get(AmenityKind.PARK).areaM2()).isEqualTo(12500.0);
    }

    @Test
    void baseDatesPerSource() {
        assertThat(repository.findBaseDates()).containsEntry(AmenitySource.STORE, STORE_DATE)
                .containsEntry(AmenitySource.PARK, LocalDate.of(2026, 3, 13));
    }

    @Test
    void reloadingReplacesOnlyThatSource() {
        store.replaceSource(AmenitySource.STORE, List.of(
                store("S9", AmenityKind.CONVENIENCE, "G20405", "새편의점", 37.3558, 126.9467)));

        assertThat(jdbc.sql("SELECT string_agg(source_id, ',' ORDER BY source_id) FROM amenity")
                .query(String.class).single()).isEqualTo("P1,S9");
    }

    private static AmenityRecord store(String id, AmenityKind kind, String code, String name, double lat, double lng) {
        return new AmenityRecord(AmenitySource.STORE, id, kind, code, name, new GeoPoint(lat, lng), null, STORE_DATE);
    }
}
