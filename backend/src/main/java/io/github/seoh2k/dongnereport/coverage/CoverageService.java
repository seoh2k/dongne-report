package io.github.seoh2k.dongnereport.coverage;

import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import io.github.seoh2k.dongnereport.ingest.TradeIngestProperties;

/**
 * 지원 지역은 수집 대상 시군구 중 실거래 수집에 한 번이라도 성공한 곳이다(결정 010).
 * 수집 대상에서 뺀 지역은 예전에 받은 기록이 있어도 세지 않는다. 다시 받지 않아 자료가 낡기 때문이다.
 */
@Service
public class CoverageService {

    /** 실거래 수집 기록의 작업 이름. 대상은 "41410-202611"처럼 시군구 코드와 거래월이다 */
    static final String TRADE_JOB = "trade";

    private final JdbcClient jdbc;
    private final List<String> regionCodes;

    public CoverageService(JdbcClient jdbc, TradeIngestProperties tradeProperties) {
        this.jdbc = jdbc;
        this.regionCodes = tradeProperties.regionCodes();
    }

    public Coverage coverage() {
        if (regionCodes.isEmpty()) {
            return CoverageLabel.of(List.of());
        }
        List<String> covered = jdbc.sql("""
                        SELECT DISTINCT split_part(target, '-', 1)
                        FROM ingest_run
                        WHERE job_name = :job AND status = 'SUCCESS'
                          AND split_part(target, '-', 1) IN (:codes)
                        """)
                .param("job", TRADE_JOB)
                .param("codes", regionCodes)
                .query(String.class)
                .list();
        return CoverageLabel.of(covered);
    }
}
