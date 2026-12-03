package io.github.seoh2k.dongnereport.coverage;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import io.github.seoh2k.dongnereport.IntegrationTest;
import io.github.seoh2k.dongnereport.ingest.TradeIngestProperties;

@IntegrationTest
class CoverageServiceTest {

    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void setUp() {
        jdbc.sql("TRUNCATE ingest_run RESTART IDENTITY").update();
    }

    private CoverageService service(String... regionCodes) {
        return new CoverageService(jdbc, new TradeIngestProperties(List.of(regionCodes), 3, 36, Duration.ZERO));
    }

    @Test
    void countsOnlyTargetRegionsWithASuccessfulTradeRun() {
        run("trade", "41410-202611", "SUCCESS");
        run("trade", "41410-202610", "FAILED");
        run("trade", "41430-202611", "FAILED");    // 실패만 있으면 세지 않는다
        run("trade", "41171-202611", "SUCCESS");   // 수집 대상이 아니면 세지 않는다
        run("kapt", "41290", "SUCCESS");           // 다른 작업의 기록은 세지 않는다

        Coverage coverage = service("41410", "41430", "41290").coverage();

        assertThat(coverage).isEqualTo(new Coverage("군포시", List.of("경기도 군포시")));
    }

    @Test
    void noRunsYetHasNoLabel() {
        assertThat(service("41410").coverage()).isEqualTo(new Coverage(null, List.of()));
        assertThat(service().coverage()).isEqualTo(new Coverage(null, List.of()));
    }

    private void run(String job, String target, String status) {
        jdbc.sql("INSERT INTO ingest_run (job_name, target, status) VALUES (:job, :target, :status)")
                .param("job", job)
                .param("target", target)
                .param("status", status)
                .update();
    }
}
