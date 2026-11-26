package io.github.seoh2k.dongnereport.trade;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcTradeReportRepository implements TradeReportRepository {

    /** 수집 기록의 대상 형식. 예: 41410-202611 (TradeIngestJob 참고) */
    private static final DateTimeFormatter TARGET_MONTH = DateTimeFormatter.ofPattern("yyyyMM");

    private final JdbcClient jdbc;

    public JdbcTradeReportRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<String> findSggCode(long groupId) {
        return jdbc.sql("SELECT sgg_code FROM complex_group WHERE id = :id")
                .param("id", groupId)
                .query(String.class)
                .optional();
    }

    /**
     * 대상 문자열이 "시군구-연월"이라 문자열 순서가 곧 연월 순서다.
     * 같은 달을 여러 번 수집했으면 가장 늦게 끝난 기록을 쓴다.
     */
    @Override
    public Optional<LatestIngest> findLatestIngest(String sggCode) {
        return jdbc.sql("""
                        SELECT target, (finished_at AT TIME ZONE 'Asia/Seoul')::date AS collected_on
                        FROM ingest_run
                        WHERE job_name = 'trade'
                          AND status = 'SUCCESS'
                          AND target LIKE :prefix
                        ORDER BY target DESC, finished_at DESC
                        LIMIT 1
                        """)
                .param("prefix", sggCode + "-%")
                .query((rs, rowNum) -> new LatestIngest(
                        YearMonth.parse(rs.getString("target").substring(sggCode.length() + 1), TARGET_MONTH),
                        rs.getObject("collected_on", LocalDate.class)))
                .optional();
    }

    /** 거래 수가 같으면 작은 면적을 앞에 둔다. 순서가 요청마다 바뀌지 않게 하려는 것이다. */
    @Override
    public List<TradeReport.AreaGroupCount> countByAreaGroup(long groupId, LocalDate from, LocalDate to) {
        return jdbc.sql("""
                        SELECT t.area_group, count(*) AS trade_count
                        FROM apt_trade t
                        JOIN complex c ON c.id = t.complex_id
                        WHERE c.group_id = :groupId
                          AND NOT t.cancelled
                          AND t.deal_date BETWEEN :from AND :to
                        GROUP BY t.area_group
                        ORDER BY trade_count DESC, t.area_group
                        """)
                .param("groupId", groupId)
                .param("from", from)
                .param("to", to)
                .query((rs, rowNum) -> new TradeReport.AreaGroupCount(
                        rs.getInt("area_group"),
                        rs.getInt("trade_count")))
                .list();
    }

    /** 같은 날 거래는 늦게 저장된 것을 앞에 둔다. apt_dong은 읽지 않는다. */
    @Override
    public List<TradeReport.Trade> findTrades(long groupId, int areaGroup, LocalDate from, LocalDate to) {
        return jdbc.sql("""
                        SELECT t.deal_date, t.amount_manwon, t.exclusive_area, t.floor
                        FROM apt_trade t
                        JOIN complex c ON c.id = t.complex_id
                        WHERE c.group_id = :groupId
                          AND t.area_group = :areaGroup
                          AND NOT t.cancelled
                          AND t.deal_date BETWEEN :from AND :to
                        ORDER BY t.deal_date DESC, t.id DESC
                        """)
                .param("groupId", groupId)
                .param("areaGroup", areaGroup)
                .param("from", from)
                .param("to", to)
                .query((rs, rowNum) -> new TradeReport.Trade(
                        rs.getObject("deal_date", LocalDate.class),
                        rs.getInt("amount_manwon"),
                        rs.getBigDecimal("exclusive_area").doubleValue(),
                        rs.getObject("floor", Integer.class)))
                .list();
    }
}
