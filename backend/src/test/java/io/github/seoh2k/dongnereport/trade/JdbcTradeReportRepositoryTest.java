package io.github.seoh2k.dongnereport.trade;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.YearMonth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import io.github.seoh2k.dongnereport.IntegrationTest;
import io.github.seoh2k.dongnereport.complex.ComplexGroupService;

@IntegrationTest
class JdbcTradeReportRepositoryTest {

    private static final LocalDate FROM = LocalDate.of(2023, 12, 1);
    private static final LocalDate TO = LocalDate.of(2026, 11, 22);

    @Autowired
    TradeReportRepository repository;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ComplexGroupService groupService;

    private long groupId;

    @BeforeEach
    void seed() {
        jdbc.sql("TRUNCATE apt_trade, complex, complex_group, ingest_run RESTART IDENTITY CASCADE").update();
        long b102 = insertComplex("41410-8", "대원칸타빌(102동)");
        long b103 = insertComplex("41410-9", "대원칸타빌(103동)");
        groupService.regroupAll();
        groupId = jdbc.sql("SELECT group_id FROM complex WHERE id = :id").param("id", b102).query(Long.class).single();

        insertTrade(b102, "2026-11-10", 50000, "84.97", 84, false, "a");
        insertTrade(b103, "2026-10-01", 48000, "84.95", 84, false, "b");
        insertTrade(b103, "2026-09-01", 99000, "84.95", 84, true, "c");
        insertTrade(b103, "2023-11-30", 30000, "84.95", 84, false, "d");
        insertTrade(b103, "2025-01-01", 40000, "59.50", 59, false, "e");
    }

    @Test
    void countsAreasOfAllBuildingsInGroupWithoutCancelledOrOutOfPeriod() {
        assertThat(repository.countByAreaGroup(groupId, FROM, TO)).containsExactly(
                new TradeReport.AreaGroupCount(84, 2),
                new TradeReport.AreaGroupCount(59, 1));
    }

    @Test
    void readsTradesNewestFirstWithActualArea() {
        assertThat(repository.findTrades(groupId, 84, FROM, TO)).containsExactly(
                new TradeReport.Trade(LocalDate.of(2026, 11, 10), 50000, 84.97, 5),
                new TradeReport.Trade(LocalDate.of(2026, 10, 1), 48000, 84.95, 5));
    }

    @Test
    void findsSggCodeOfGroup() {
        assertThat(repository.findSggCode(groupId)).contains("41410");
        assertThat(repository.findSggCode(9999)).isEmpty();
    }

    @Test
    void latestIngestIsNewestSuccessfulMonth() {
        insertRun("41410-202610", "SUCCESS", "2026-11-22T01:00:00+09:00");
        insertRun("41410-202611", "SUCCESS", "2026-11-21T23:30:00+09:00");
        // 실패한 기록과 다른 지역의 기록은 기준이 되지 않는다.
        insertRun("41410-202612", "FAILED", "2026-12-01T04:00:00+09:00");
        insertRun("41000-202612", "SUCCESS", "2026-12-01T04:00:00+09:00");

        TradeReportRepository.LatestIngest latest = repository.findLatestIngest("41410").orElseThrow();

        assertThat(latest.month()).isEqualTo(YearMonth.of(2026, 11));
        assertThat(latest.collectedOn()).isEqualTo(LocalDate.of(2026, 11, 21));
    }

    @Test
    void noIngestGivesEmpty() {
        assertThat(repository.findLatestIngest("41410")).isEmpty();
    }

    private long insertComplex(String aptSeq, String name) {
        return jdbc.sql("""
                        INSERT INTO complex (apt_seq, name, sgg_code, umd_name, road_address, build_year)
                        VALUES (:aptSeq, :name, '41410', '당정동', '당정역로 1', 2009)
                        RETURNING id
                        """)
                .param("aptSeq", aptSeq)
                .param("name", name)
                .query(Long.class)
                .single();
    }

    private void insertTrade(long complexId, String date, int amount, String area, int areaGroup,
                             boolean cancelled, String key) {
        jdbc.sql("""
                        INSERT INTO apt_trade (complex_id, deal_date, amount_manwon, exclusive_area, area_group,
                                               floor, apt_dong, cancelled, natural_key)
                        VALUES (:complexId, CAST(:date AS date), :amount, CAST(:area AS numeric), :areaGroup,
                                5, '102', :cancelled, :key)
                        """)
                .param("complexId", complexId)
                .param("date", date)
                .param("amount", amount)
                .param("area", area)
                .param("areaGroup", areaGroup)
                .param("cancelled", cancelled)
                .param("key", key)
                .update();
    }

    private void insertRun(String target, String status, String finishedAt) {
        jdbc.sql("""
                        INSERT INTO ingest_run (job_name, target, status, finished_at)
                        VALUES ('trade', :target, :status, CAST(:finishedAt AS timestamptz))
                        """)
                .param("target", target)
                .param("status", status)
                .param("finishedAt", finishedAt)
                .update();
    }
}
