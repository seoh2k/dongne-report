package io.github.seoh2k.dongnereport.complex;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import io.github.seoh2k.dongnereport.IntegrationTest;

@IntegrationTest
class JdbcComplexDetailRepositoryTest {

    @Autowired
    ComplexDetailRepository repository;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ComplexGroupService groupService;

    @BeforeEach
    void seed() {
        jdbc.sql("TRUNCATE complex_location, apt_trade, complex, complex_group, kapt_complex RESTART IDENTITY CASCADE")
                .update();
    }

    @Test
    void usesGroupNameAndBuildingWithMostTrades() {
        long b102 = insertComplex("41410-8", "대원칸타빌(102동)", "당정역로76번길 8");
        long b103 = insertComplex("41410-9", "대원칸타빌(103동)", "당정역로64번길 9");
        groupService.regroupAll();
        insertTrade(b102, false, "a");
        insertTrade(b103, false, "b");
        insertTrade(b103, false, "c");
        // 해제된 거래는 대표 건물을 고를 때 세지 않는다.
        insertTrade(b102, true, "d");
        insertTrade(b102, true, "e");
        // 실제로는 수집이 끝날 때 대표 건물을 다시 계산한다(결정 009).
        groupService.refreshRepresentatives();

        ComplexDetailRepository.Row row = repository.find(groupIdOf(b102)).orElseThrow();

        assertThat(row.name()).isEqualTo("대원칸타빌");
        assertThat(row.sggCode()).isEqualTo("41410");
        assertThat(row.roadAddress()).isEqualTo("당정역로64번길 9");
        assertThat(row.buildYear()).isEqualTo(2009);
        assertThat(row.location()).isNull();
    }

    @Test
    void usesLocationOfRepresentativeBuilding() {
        long b102 = insertComplex("41410-8", "대원칸타빌(102동)", "당정역로76번길 8");
        long b103 = insertComplex("41410-9", "대원칸타빌(103동)", "당정역로64번길 9");
        groupService.regroupAll();
        insertTrade(b103, false, "a");
        insertLocation(b102, 37.1, 126.1);
        insertLocation(b103, 37.3557, 126.9466);
        // 실제로는 수집이 끝날 때 대표 건물을 다시 계산한다(결정 009).
        groupService.refreshRepresentatives();

        ComplexDetailRepository.Row row = repository.find(groupIdOf(b102)).orElseThrow();

        assertThat(row.location().lat()).isCloseTo(37.3557, within(1e-9));
        assertThat(row.location().lng()).isCloseTo(126.9466, within(1e-9));
    }

    @Test
    void attachesKaptInfoWhenLinkedBuildingsShareOneCode() {
        long b102 = insertComplex("41410-8", "대원칸타빌(102동)", "당정역로76번길 8");
        long b103 = insertComplex("41410-9", "대원칸타빌(103동)", "당정역로64번길 9");
        long b104 = insertComplex("41410-10", "대원칸타빌(104동)", "당정역로64번길 11");
        groupService.regroupAll();
        insertKapt("A1", 300, 40, 60);
        link(b102, "A1", "LINKED");
        link(b103, "A1", "LINKED");
        // 연결되지 않은 건물이 섞여 있어도 연결된 건물이 모두 같으면 보여준다.
        link(b104, null, "NONE");

        ComplexInfo info = repository.find(groupIdOf(b102)).orElseThrow().info();

        assertThat(info.householdCount()).isEqualTo(300);
        assertThat(info.heating()).isEqualTo("지역난방");
        assertThat(info.parkingCount()).isEqualTo(100);
        assertThat(info.approvalDate()).isEqualTo(java.time.LocalDate.of(2009, 5, 1));
        assertThat(info.baseDate()).isEqualTo(java.time.LocalDate.of(2026, 12, 2));
    }

    @Test
    void leavesInfoOutWhenLinkedBuildingsDiffer() {
        long b102 = insertComplex("41410-8", "대원칸타빌(102동)", "당정역로76번길 8");
        long b103 = insertComplex("41410-9", "대원칸타빌(103동)", "당정역로64번길 9");
        groupService.regroupAll();
        insertKapt("A1", 300, 40, 60);
        insertKapt("A2", 100, 10, 0);
        link(b102, "A1", "LINKED");
        link(b103, "A2", "LINKED");

        assertThat(repository.find(groupIdOf(b102)).orElseThrow().info()).isNull();
    }

    @Test
    void unknownGroupIsEmpty() {
        assertThat(repository.find(9999)).isEmpty();
    }

    private void insertKapt(String code, int households, int parkingGround, int parkingUnderground) {
        jdbc.sql("""
                        INSERT INTO kapt_complex (kapt_code, name, sgg_code, bjd_code, household_count, approval_date,
                                                  heating, parking_ground, parking_underground, info_fetched_at)
                        VALUES (:code, '대원칸타빌', '41410', '4141011000', :households, DATE '2009-05-01',
                                '지역난방', :ground, :underground, TIMESTAMPTZ '2026-12-02 06:00:00+09')
                        """)
                .param("code", code)
                .param("households", households)
                .param("ground", parkingGround)
                .param("underground", parkingUnderground)
                .update();
    }

    private void link(long complexId, String kaptCode, String status) {
        jdbc.sql("UPDATE complex SET kapt_code = :code, link_status = :status WHERE id = :id")
                .param("code", kaptCode)
                .param("status", status)
                .param("id", complexId)
                .update();
    }

    private long groupIdOf(long complexId) {
        return jdbc.sql("SELECT group_id FROM complex WHERE id = :id").param("id", complexId).query(Long.class).single();
    }

    private long insertComplex(String aptSeq, String name, String road) {
        return jdbc.sql("""
                        INSERT INTO complex (apt_seq, name, sgg_code, umd_name, road_address, build_year)
                        VALUES (:aptSeq, :name, '41410', '당정동', :road, 2009)
                        RETURNING id
                        """)
                .param("aptSeq", aptSeq)
                .param("name", name)
                .param("road", road)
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

    private void insertTrade(long complexId, boolean cancelled, String key) {
        jdbc.sql("""
                        INSERT INTO apt_trade (complex_id, deal_date, amount_manwon, exclusive_area, area_group,
                                               floor, cancelled, natural_key)
                        VALUES (:complexId, DATE '2026-10-01', 50000, 84.97, 84, 5, :cancelled, :key)
                        """)
                .param("complexId", complexId)
                .param("cancelled", cancelled)
                .param("key", key)
                .update();
    }
}
