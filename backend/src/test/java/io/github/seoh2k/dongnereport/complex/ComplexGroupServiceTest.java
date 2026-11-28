package io.github.seoh2k.dongnereport.complex;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import io.github.seoh2k.dongnereport.IntegrationTest;

@IntegrationTest
class ComplexGroupServiceTest {

    @Autowired
    ComplexGroupService groupService;

    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void clean() {
        jdbc.sql("TRUNCATE apt_trade, complex, complex_group RESTART IDENTITY CASCADE").update();
        jdbc.sql("DELETE FROM complex_group_override WHERE apt_seq LIKE 'T-%'").update();
    }

    @AfterEach
    void removeTestOverrides() {
        jdbc.sql("DELETE FROM complex_group_override WHERE apt_seq LIKE 'T-%'").update();
    }

    @Test
    void buildingsWithSameCleanedNameInSameDongBecomeOneGroup() {
        insert("T-1", "대원칸타빌(102동)", "당정동");
        insert("T-2", "대원칸타빌(104동,105동)", "당정동");
        insert("T-3", "래미안하이어스", "산본동");

        groupService.regroupAll();

        assertThat(groups()).containsExactlyInAnyOrder(
                Map.of("name", "대원칸타빌", "members", 2L),
                Map.of("name", "래미안하이어스", "members", 1L));
    }

    @Test
    void sameNameInDifferentDongStaysSeparate() {
        insert("T-1", "덕산(101동)(1,2호)", "당정동");
        insert("T-2", "덕산101동(901-1)", "당동");

        groupService.regroupAll();

        assertThat(groups()).hasSize(2);
    }

    @Test
    void overrideSplitsGroupThatNameRuleWouldMerge() {
        insert("T-1", "상훈(B동)", "당정동");
        insert("T-2", "상훈(A동)(1007-6)", "당정동");
        insert("T-3", "상훈(A동)(976-2)", "당정동");
        insert("T-4", "상훈비동", "당정동");
        overrideGroup("T-3", "상훈|한세로78번길3");
        overrideGroup("T-4", "상훈|한세로78번길3");

        groupService.regroupAll();

        assertThat(groups()).containsExactlyInAnyOrder(
                Map.of("name", "상훈", "members", 2L),
                Map.of("name", "상훈", "members", 2L));
        assertThat(groupKeyOf("T-1")).isEqualTo(groupKeyOf("T-2"));
        assertThat(groupKeyOf("T-3")).isEqualTo(groupKeyOf("T-4")).isNotEqualTo(groupKeyOf("T-1"));
    }

    @Test
    void regroupingTwiceGivesSameResultAndRemovesEmptyGroups() {
        insert("T-1", "개성하이뷰(102동)", "산본동");
        insert("T-2", "개성하이뷰(103동)", "산본동");
        groupService.regroupAll();
        long groupId = groupIdOf("T-1");

        overrideGroup("T-1", "개성하이뷰-분리");
        overrideGroup("T-2", "개성하이뷰-분리");
        ComplexGroupService.RegroupResult result = groupService.regroupAll();

        assertThat(result.groups()).isEqualTo(1);
        assertThat(result.removedEmptyGroups()).isEqualTo(1);
        assertThat(groupIdOf("T-1")).isNotEqualTo(groupId);

        ComplexGroupService.RegroupResult again = groupService.regroupAll();
        assertThat(again.groups()).isEqualTo(1);
        assertThat(again.removedEmptyGroups()).isZero();
    }

    @Test
    void representativeIsBuildingWithMostActiveTradesAndFollowsNewTrades() {
        insert("T-1", "대원칸타빌(102동)", "당정동");
        insert("T-2", "대원칸타빌(103동)", "당정동");
        groupService.regroupAll();
        long b102 = complexIdOf("T-1");
        long b103 = complexIdOf("T-2");
        // 새 묶음은 처음 들어온 건물이 임시 대표다.
        assertThat(representativeOf("T-1")).isEqualTo(b102);

        trade(b103, false, "a");
        trade(b102, true, "b");
        trade(b102, true, "c");
        groupService.refreshRepresentatives();
        // 해제된 거래는 세지 않으므로 103동이 대표다.
        assertThat(representativeOf("T-1")).isEqualTo(b103);

        trade(b102, false, "d");
        trade(b102, false, "e");
        assertThat(groupService.refreshRepresentatives()).isEqualTo(1);
        assertThat(representativeOf("T-1")).isEqualTo(b102);
        assertThat(groupService.refreshRepresentatives()).isZero();
    }

    private long complexIdOf(String aptSeq) {
        return jdbc.sql("SELECT id FROM complex WHERE apt_seq = :aptSeq")
                .param("aptSeq", aptSeq).query(Long.class).single();
    }

    private long representativeOf(String aptSeq) {
        return jdbc.sql("""
                        SELECT g.representative_complex_id FROM complex c JOIN complex_group g ON g.id = c.group_id
                        WHERE c.apt_seq = :aptSeq
                        """)
                .param("aptSeq", aptSeq).query(Long.class).single();
    }

    private void trade(long complexId, boolean cancelled, String key) {
        jdbc.sql("""
                        INSERT INTO apt_trade (complex_id, deal_date, amount_manwon, exclusive_area, area_group,
                                               floor, cancelled, natural_key)
                        VALUES (:complexId, DATE '2026-09-01', 50000, 84.9, 84, 3, :cancelled, :key)
                        """)
                .param("complexId", complexId)
                .param("cancelled", cancelled)
                .param("key", "k-" + key)
                .update();
    }

    private void insert(String aptSeq, String name, String dong) {
        jdbc.sql("""
                        INSERT INTO complex (apt_seq, name, sgg_code, umd_name)
                        VALUES (:aptSeq, :name, '41410', :dong)
                        """)
                .param("aptSeq", aptSeq)
                .param("name", name)
                .param("dong", dong)
                .update();
    }

    private void overrideGroup(String aptSeq, String groupKey) {
        jdbc.sql("""
                        INSERT INTO complex_group_override (apt_seq, group_key, name, reason)
                        VALUES (:aptSeq, :groupKey, :name, '테스트')
                        ON CONFLICT (apt_seq) DO UPDATE SET group_key = EXCLUDED.group_key
                        """)
                .param("aptSeq", aptSeq)
                .param("groupKey", groupKey)
                .param("name", groupKey.split("[|-]")[0])
                .update();
    }

    private List<Map<String, Object>> groups() {
        return jdbc.sql("""
                        SELECT g.name, count(c.id) AS members
                        FROM complex_group g JOIN complex c ON c.group_id = g.id
                        GROUP BY g.id, g.name
                        """)
                .query().listOfRows();
    }

    private long groupIdOf(String aptSeq) {
        return jdbc.sql("SELECT group_id FROM complex WHERE apt_seq = :aptSeq")
                .param("aptSeq", aptSeq).query(Long.class).single();
    }

    private String groupKeyOf(String aptSeq) {
        return jdbc.sql("""
                        SELECT g.group_key FROM complex c JOIN complex_group g ON g.id = c.group_id
                        WHERE c.apt_seq = :aptSeq
                        """)
                .param("aptSeq", aptSeq).query(String.class).single();
    }
}
