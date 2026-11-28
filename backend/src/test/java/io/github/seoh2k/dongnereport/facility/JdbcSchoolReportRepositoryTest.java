package io.github.seoh2k.dongnereport.facility;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import io.github.seoh2k.dongnereport.IntegrationTest;
import io.github.seoh2k.dongnereport.common.GeoPoint;
import io.github.seoh2k.dongnereport.complex.ComplexGroupService;

/** 학교 적재(SchoolStore)와 가까운 학교 조회를 함께 확인한다. 테스트용 학교는 실제 학교가 아니다. */
@IntegrationTest
class JdbcSchoolReportRepositoryTest {

    private static final GeoPoint ORIGIN = new GeoPoint(37.3557, 126.9466);
    private static final LocalDate BASE = LocalDate.of(2026, 3, 20);

    @Autowired
    SchoolReportRepository repository;

    @Autowired
    SchoolStore store;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ComplexGroupService groupService;

    @BeforeEach
    void setUp() {
        jdbc.sql("TRUNCATE school, complex_location, apt_trade, complex, complex_group RESTART IDENTITY CASCADE")
                .update();
        store.replaceAll(List.of(
                school("E1", "가까운초", SchoolLevel.ELEMENTARY, 37.3560, 126.9470),
                school("E2", "중간초", SchoolLevel.ELEMENTARY, 37.3600, 126.9500),
                school("E3", "세번째초", SchoolLevel.ELEMENTARY, 37.3650, 126.9550),
                school("M1", "먼중", SchoolLevel.MIDDLE, 37.3800, 126.9800),
                school("H1", "고", SchoolLevel.HIGH, 37.3700, 126.9466)));
    }

    @Test
    void findsTwoNearestPerLevelWithinRadius() {
        List<SchoolReportRepository.Row> rows = repository.findNearby(ORIGIN, 2000, 2);

        assertThat(rows).extracting(SchoolReportRepository.Row::name).containsExactlyInAnyOrder("가까운초", "중간초", "고");
        SchoolReportRepository.Row nearest = rows.stream().filter(r -> r.name().equals("가까운초")).findFirst().orElseThrow();
        // 위도 0.0003도, 경도 0.0004도 차이. 약 49m
        assertThat(nearest.distanceM()).isBetween(45, 55);
        assertThat(nearest.level()).isEqualTo(SchoolLevel.ELEMENTARY);
    }

    @Test
    void replacingKeepsOnlyNewFileContents() {
        int count = store.replaceAll(List.of(school("E9", "새초", SchoolLevel.ELEMENTARY, 37.3558, 126.9467)));

        assertThat(count).isEqualTo(1);
        assertThat(repository.findNearby(ORIGIN, 2000, 2)).extracting(SchoolReportRepository.Row::name)
                .containsExactly("새초");
    }

    @Test
    void baseDateComesFromFile() {
        assertThat(repository.findBaseDate()).contains(BASE);
        store.replaceAll(List.of());
        assertThat(repository.findBaseDate()).isEmpty();
    }

    @Test
    void groupLocationIsRepresentativeBuildingLocation() {
        long b102 = insertComplex("41410-8", "대원칸타빌(102동)");
        long b103 = insertComplex("41410-9", "대원칸타빌(103동)");
        groupService.regroupAll();
        jdbc.sql("""
                        INSERT INTO apt_trade (complex_id, deal_date, amount_manwon, exclusive_area, area_group, natural_key)
                        VALUES (:id, DATE '2026-10-01', 50000, 84.97, 84, 'k1')
                        """).param("id", b103).update();
        // 실제로는 수집이 끝날 때 대표 건물을 다시 계산한다(결정 009).
        groupService.refreshRepresentatives();
        long groupId = jdbc.sql("SELECT group_id FROM complex WHERE id = :id").param("id", b102)
                .query(Long.class).single();

        assertThat(repository.groupExists(groupId)).isTrue();
        assertThat(repository.groupExists(9999)).isFalse();
        // 대표 건물(103동)의 좌표가 없으면 102동 좌표가 있어도 쓰지 않는다.
        insertLocation(b102, 37.1, 126.1);
        assertThat(repository.findGroupLocation(groupId)).isEmpty();

        insertLocation(b103, 37.3557, 126.9466);
        GeoPoint location = repository.findGroupLocation(groupId).orElseThrow();
        assertThat(location.lat()).isEqualTo(37.3557);
        assertThat(location.lng()).isEqualTo(126.9466);
    }

    private static SchoolRecord school(String id, String name, SchoolLevel level, double lat, double lng) {
        return new SchoolRecord(id, name, level, false, null, new GeoPoint(lat, lng), BASE);
    }

    private long insertComplex(String aptSeq, String name) {
        return jdbc.sql("""
                        INSERT INTO complex (apt_seq, name, sgg_code, umd_name)
                        VALUES (:aptSeq, :name, '41410', '당정동')
                        RETURNING id
                        """)
                .param("aptSeq", aptSeq)
                .param("name", name)
                .query(Long.class)
                .single();
    }

    private void insertLocation(long complexId, double lat, double lng) {
        jdbc.sql("""
                        INSERT INTO complex_location (complex_id, location, source, address_used, expires_at)
                        VALUES (:id, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography, 'TEST', '주소',
                                now() + interval '30 days')
                        """)
                .param("id", complexId)
                .param("lat", lat)
                .param("lng", lng)
                .update();
    }
}
