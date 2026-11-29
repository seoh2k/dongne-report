package io.github.seoh2k.dongnereport.complex;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import io.github.seoh2k.dongnereport.IntegrationTest;

@IntegrationTest
class PopularComplexRepositoryTest {

    @Autowired
    PopularComplexRepository repository;

    @Autowired
    ComplexGroupService groupService;

    @Autowired
    JdbcClient jdbc;

    private int key;

    @BeforeEach
    void clean() {
        jdbc.sql("UPDATE complex_group SET representative_complex_id = NULL").update();
        jdbc.sql("TRUNCATE apt_trade, complex_location, complex, complex_group RESTART IDENTITY CASCADE").update();
    }

    @Test
    void ranksGroupsByActiveTradesInLastThreeMonthsFromLatestDeal() {
        long busy = complex("T-1", "래미안하이어스");
        long quiet = complex("T-2", "율곡");
        long old = complex("T-3", "충무주공");
        long b102 = complex("T-4", "대원칸타빌(102동)");
        long b103 = complex("T-5", "대원칸타빌(103동)");
        groupService.regroupAll();
        LocalDate latest = LocalDate.of(2026, 11, 20);
        trades(busy, latest, 3, false);
        trades(quiet, latest.minusMonths(1), 1, false);
        // 해제된 거래와 3개월보다 오래된 거래는 세지 않는다.
        trades(quiet, latest, 5, true);
        trades(old, latest.minusMonths(4), 9, false);
        // 여러 건물을 묶은 단지는 건물 거래를 합쳐서 센다.
        trades(b102, latest, 1, false);
        trades(b103, latest, 1, false);
        groupService.refreshRepresentatives();

        List<PopularComplex> top = repository.findTop(5);

        assertThat(top).extracting(PopularComplex::name).containsExactly("래미안하이어스", "대원칸타빌", "율곡");
        assertThat(top).extracting(PopularComplex::tradeCount).containsExactly(3, 2, 1);
        assertThat(top.get(0).dongName()).isEqualTo("산본동");
        assertThat(top.get(0).roadAddress()).isEqualTo("금산로 91");
    }

    @Test
    void appliesLimit() {
        long a = complex("T-1", "가");
        long b = complex("T-2", "나");
        groupService.regroupAll();
        trades(a, LocalDate.of(2026, 11, 1), 2, false);
        trades(b, LocalDate.of(2026, 11, 1), 1, false);

        assertThat(repository.findTop(1)).extracting(PopularComplex::name).containsExactly("가");
    }

    @Test
    void emptyWhenNoTrades() {
        assertThat(repository.findTop(5)).isEmpty();
    }

    private long complex(String aptSeq, String name) {
        return jdbc.sql("""
                        INSERT INTO complex (apt_seq, name, sgg_code, umd_name, road_address, build_year)
                        VALUES (:aptSeq, :name, '41410', '산본동', '금산로 91', 2010)
                        RETURNING id
                        """)
                .param("aptSeq", aptSeq)
                .param("name", name)
                .query(Long.class)
                .single();
    }

    private void trades(long complexId, LocalDate date, int count, boolean cancelled) {
        for (int i = 0; i < count; i++) {
            jdbc.sql("""
                            INSERT INTO apt_trade (complex_id, deal_date, amount_manwon, exclusive_area, area_group,
                                                   floor, cancelled, natural_key)
                            VALUES (:complexId, :date, 50000, 84.9, 84, 3, :cancelled, :key)
                            """)
                    .param("complexId", complexId)
                    .param("date", date)
                    .param("cancelled", cancelled)
                    .param("key", "k-" + (key++))
                    .update();
        }
    }
}
