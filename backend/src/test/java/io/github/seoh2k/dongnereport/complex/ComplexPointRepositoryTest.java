package io.github.seoh2k.dongnereport.complex;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import io.github.seoh2k.dongnereport.IntegrationTest;

@IntegrationTest
class ComplexPointRepositoryTest {

    /** 군포시가 다 들어가는 범위 */
    static final MapBounds GUNPO = new MapBounds(37.30, 126.88, 37.40, 127.00);

    @Autowired
    ComplexPointRepository repository;

    @Autowired
    ComplexGroupService groupService;

    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void clean() {
        jdbc.sql("UPDATE complex_group SET representative_complex_id = NULL").update();
        jdbc.sql("TRUNCATE apt_trade, complex_location, complex, complex_group RESTART IDENTITY CASCADE").update();
    }

    @Test
    void usesCoordinateOfBuildingWithMostTrades() {
        long b102 = insertComplex("T-1", "대원칸타빌(102동)");
        long b103 = insertComplex("T-2", "대원칸타빌(103동)");
        groupService.regroupAll();
        insertTrades(b103, 3);
        insertTrades(b102, 1);
        insertLocation(b102, 37.340, 126.940);
        insertLocation(b103, 37.350, 126.950);
        // 실제로는 수집이 끝날 때 대표 건물을 다시 계산한다(결정 009).
        groupService.refreshRepresentatives();

        ComplexMapView view = repository.findIn(GUNPO);

        assertThat(view.clusters()).isEmpty();
        assertThat(view.complexes()).hasSize(1);
        assertThat(view.complexes().get(0).name()).isEqualTo("대원칸타빌");
        assertThat(view.complexes().get(0).lat()).isCloseTo(37.350, within(1e-6));
    }

    @Test
    void returnsOnlyComplexesInsideBounds() {
        long inside = insertComplex("T-1", "래미안하이어스");
        long outside = insertComplex("T-2", "강남단지");
        groupService.regroupAll();
        insertLocation(inside, 37.369, 126.937);
        insertLocation(outside, 37.500, 127.050);

        assertThat(repository.findIn(GUNPO).complexes()).extracting(ComplexPoint::name)
                .containsExactly("래미안하이어스");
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
        groupService.refreshRepresentatives();

        assertThat(repository.findIn(GUNPO).complexes()).extracting(ComplexPoint::name)
                .containsExactly("래미안하이어스");
    }

    @Test
    void manyComplexesAreGroupedIntoNumbersAndLoneOnesStayAsPins() {
        // 두 곳에 200곳씩 몰려 있고, 한 곳에 단지가 하나뿐이다. 모두 합쳐 401곳으로 기준(300)을 넘는다.
        insertMany("A", 200, 37.310, 126.890);
        insertMany("B", 200, 37.390, 126.990);
        insertMany("C", 1, 37.310, 126.990);

        ComplexMapView view = repository.findIn(GUNPO);

        assertThat(view.clusters()).extracting(ComplexCluster::count).containsExactlyInAnyOrder(200, 200);
        assertThat(view.complexes()).extracting(ComplexPoint::name).containsExactly("C-0");
        ComplexCluster first = view.clusters().stream().filter(c -> c.lat() < 37.35).findFirst().orElseThrow();
        assertThat(first.lat()).isCloseTo(37.310, within(1e-3));
        assertThat(first.lng()).isCloseTo(126.890, within(1e-3));
    }

    /** 한 점 근처(약 10m 안)에 단지 묶음을 count개 만든다. 대표 건물과 좌표를 직접 넣는다 */
    private void insertMany(String prefix, int count, double lat, double lng) {
        // 한 SQL 문장 안에서 넣은 행은 같은 문장의 바깥 UPDATE에서 보이지 않아서, 문장을 나눈다.
        jdbc.sql("""
                        INSERT INTO complex (apt_seq, name, sgg_code, umd_name)
                        SELECT :prefix || '-' || n, :prefix || '-' || n, '41410', '당정동'
                        FROM generate_series(0, :count - 1) n
                        """)
                .param("prefix", prefix)
                .param("count", count)
                .update();
        jdbc.sql("""
                        INSERT INTO complex_group (sgg_code, umd_name, group_key, name)
                        SELECT '41410', '당정동', c.name, c.name FROM complex c WHERE c.name LIKE :prefix || '-%'
                        """)
                .param("prefix", prefix)
                .update();
        jdbc.sql("""
                        UPDATE complex c SET group_id = g.id
                        FROM complex_group g WHERE g.group_key = c.name AND c.name LIKE :prefix || '-%'
                        """)
                .param("prefix", prefix)
                .update();
        jdbc.sql("""
                        UPDATE complex_group g SET representative_complex_id = c.id
                        FROM complex c WHERE c.group_id = g.id AND c.name LIKE :prefix || '-%'
                        """)
                .param("prefix", prefix)
                .update();
        jdbc.sql("""
                        INSERT INTO complex_location (complex_id, location, source, address_used, expires_at)
                        SELECT c.id,
                               ST_SetSRID(ST_MakePoint(:lng + (c.id % 10) * 0.00001, :lat), 4326)::geography,
                               'TEST', '테스트 주소', now() + INTERVAL '30 days'
                        FROM complex c WHERE c.name LIKE :prefix || '-%'
                        """)
                .param("prefix", prefix)
                .param("lat", lat)
                .param("lng", lng)
                .update();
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
