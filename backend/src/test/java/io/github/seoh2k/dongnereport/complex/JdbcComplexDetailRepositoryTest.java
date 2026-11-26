package io.github.seoh2k.dongnereport.complex;

import static org.assertj.core.api.Assertions.assertThat;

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
        jdbc.sql("TRUNCATE apt_trade, complex, complex_group RESTART IDENTITY CASCADE").update();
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

        ComplexDetailRepository.Row row = repository.find(groupIdOf(b102)).orElseThrow();

        assertThat(row.name()).isEqualTo("대원칸타빌");
        assertThat(row.sggCode()).isEqualTo("41410");
        assertThat(row.roadAddress()).isEqualTo("당정역로64번길 9");
        assertThat(row.buildYear()).isEqualTo(2009);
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
