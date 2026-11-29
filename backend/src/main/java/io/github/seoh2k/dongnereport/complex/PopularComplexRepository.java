package io.github.seoh2k.dongnereport.complex;

import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * 최근 거래가 많은 단지 묶음.
 * 기간은 오늘이 아니라 마지막 거래일부터 3개월이다. 수집이 늦어져도 목록이 비거나 줄지 않게 한다(결정 005와 같은 이유).
 * 해제된 거래는 세지 않는다.
 */
@Repository
public class PopularComplexRepository {

    private final JdbcClient jdbc;

    public PopularComplexRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public List<PopularComplex> findTop(int limit) {
        return jdbc.sql("""
                        WITH latest AS (SELECT max(deal_date) AS d FROM apt_trade WHERE NOT cancelled)
                        SELECT g.id, g.name, g.umd_name AS dong_name, rep.road_address, rep.build_year,
                               count(t.id)::int AS trade_count
                        FROM latest
                        JOIN apt_trade t ON NOT t.cancelled AND t.deal_date > latest.d - INTERVAL '3 months'
                        JOIN complex c ON c.id = t.complex_id
                        JOIN complex_group g ON g.id = c.group_id
                        JOIN complex rep ON rep.id = g.representative_complex_id
                        GROUP BY g.id, g.name, g.umd_name, rep.road_address, rep.build_year
                        ORDER BY trade_count DESC, g.name, g.id
                        LIMIT :limit
                        """)
                .param("limit", limit)
                .query(PopularComplex.class)
                .list();
    }
}
