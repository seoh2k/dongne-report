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
        jdbc.sql("TRUNCATE complex_location, apt_trade, complex, complex_group RESTART IDENTITY CASCADE").update();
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
    void unknownGroupIsEmpty() {
        assertThat(repository.find(9999)).isEmpty();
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
