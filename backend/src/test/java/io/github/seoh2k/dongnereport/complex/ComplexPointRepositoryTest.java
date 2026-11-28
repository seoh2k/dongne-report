package io.github.seoh2k.dongnereport.complex;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import io.github.seoh2k.dongnereport.IntegrationTest;

@IntegrationTest
class ComplexPointRepositoryTest {

    @Autowired
    ComplexPointRepository repository;

    @Autowired
    ComplexGroupService groupService;

    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void seed() {
        jdbc.sql("TRUNCATE apt_trade, complex_location, complex, complex_group RESTART IDENTITY CASCADE").update();
    }

    @Test
    void usesCoordinateOfBuildingWithMostTrades() {
        long b102 = insertComplex("T-1", "대원칸타빌(102동)");
        long b103 = insertComplex("T-2", "대원칸타빌(103동)");
        groupService.regroupAll();
        insertTrades(b103, 3);
        insertTrades(b102, 1);
        insertLocation(b102, 37.100, 126.900);
        insertLocation(b103, 37.200, 126.950);

        List<ComplexPoint> points = repository.findAll();

        assertThat(points).hasSize(1);
        assertThat(points.get(0).name()).isEqualTo("대원칸타빌");
        assertThat(points.get(0).lat()).isCloseTo(37.200, within(1e-6));
        assertThat(points.get(0).lng()).isCloseTo(126.950, within(1e-6));
    }

    @Test
    void skipsGroupWhoseRepresentativeHasNoCoordinate() {
        long located = insertComplex("T-1", "래미안하이어스");
        long rep = insertComplex("T-2", "개성하이뷰(102동)");
        long other = insertComplex("T-3", "개성하이뷰(103동)");
        groupService.regroupAll();
        insertTrades(rep, 2);
        insertLocation(located, 37.369, 126.937);
        insertLocation(other, 37.360, 126.930);

        assertThat(repository.findAll()).extracting(ComplexPoint::name).containsExactly("래미안하이어스");
    }

    private long insertComplex(String aptSeq, String name) {
        return jdbc.sql("""
                        INSERT INTO complex (apt_seq, name, sgg_code, umd_name, road_address)
                        VALUES (:aptSeq, :name, '41410', '당정동', '당정역로 1')
                        RETURNING id
                        """)
                .param("aptSeq", aptSeq)
                .param("name", name)
                .query(Long.class)
                .single();
    }

    private void insertTrades(long complexId, int count) {
        for (int i = 0; i < count; i++) {
            jdbc.sql("""
                            INSERT INTO apt_trade (complex_id, deal_date, amount_manwon, exclusive_area, area_group,
                                                   floor, cancelled, natural_key)
                            VALUES (:complexId, DATE '2026-09-01', 50000, 84.9, 84, 3, FALSE, :key)
                            """)
                    .param("complexId", complexId)
                    .param("key", "k-" + complexId + "-" + i)
                    .update();
        }
    }

    private void insertLocation(long complexId, double lat, double lng) {
        jdbc.sql("""
                        INSERT INTO complex_location (complex_id, location, source, address_used, expires_at)
                        VALUES (:complexId, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography,
                                'TEST', '테스트 주소', now() + INTERVAL '30 days')
                        """)
                .param("complexId", complexId)
                .param("lat", lat)
                .param("lng", lng)
                .update();
    }
}
