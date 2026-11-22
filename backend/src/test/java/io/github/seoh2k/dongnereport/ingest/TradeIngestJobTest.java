package io.github.seoh2k.dongnereport.ingest;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;

import io.github.seoh2k.dongnereport.IntegrationTest;
import io.github.seoh2k.dongnereport.external.ExternalApiException;
import io.github.seoh2k.dongnereport.external.molit.RawTrade;
import io.github.seoh2k.dongnereport.external.molit.TradeSource;

@IntegrationTest
@Import(TradeIngestJobTest.FakeSourceConfig.class)
class TradeIngestJobTest {

    static final YearMonth OK_MONTH = YearMonth.of(2026, 8);
    static final YearMonth FAILING_MONTH = YearMonth.of(2026, 9);

    @Autowired
    TradeIngestJob job;

    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void cleanTables() {
        jdbc.sql("TRUNCATE apt_trade, complex, ingest_run RESTART IDENTITY CASCADE").update();
    }

    @Test
    void oneFailingMonthDoesNotStopOthersAndIsRecorded() {
        IngestSummary summary = job.run(List.of(OK_MONTH, FAILING_MONTH));

        assertThat(summary.succeeded()).isEqualTo(1);
        assertThat(summary.failed()).isEqualTo(1);
        assertThat(summary.inserted()).isEqualTo(1);

        List<Map<String, Object>> runs = jdbc.sql(
                        "SELECT target, status, row_count, error_message FROM ingest_run ORDER BY id")
                .query().listOfRows();
        assertThat(runs).hasSize(2);
        assertThat(runs.get(0)).containsEntry("target", "41410-202608").containsEntry("status", "SUCCESS");
        assertThat(runs.get(1)).containsEntry("target", "41410-202609").containsEntry("status", "FAILED");
        assertThat((String) runs.get(1).get("error_message")).contains("HTTP_ERROR");
    }

    @Test
    void monthsBackIncludesCurrentMonthOldestFirst() {
        assertThat(TradeIngestJob.monthsBack(YearMonth.of(2026, 1), 3))
                .containsExactly(YearMonth.of(2025, 11), YearMonth.of(2025, 12), YearMonth.of(2026, 1));
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FakeSourceConfig {

        @Bean
        @Primary
        TradeSource fakeTradeSource() {
            return (regionCode, month) -> {
                if (month.equals(FAILING_MONTH)) {
                    throw new ExternalApiException("실거래 API 오류: HTTP_ERROR (코드 04)", true);
                }
                return List.of(new RawTrade("41410-1322", "래미안하이어스", "41410", "산본동", "1240",
                        "금산로", "00091", "00000", "2010", "2026", "8", "14",
                        "107,000", "84.97", "7", "", ""));
            };
        }
    }
}
