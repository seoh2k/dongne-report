package io.github.seoh2k.dongnereport.complex;

import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcComplexDetailRepository implements ComplexDetailRepository {

    private final JdbcClient jdbc;

    public JdbcComplexDetailRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * 대표 건물을 고르는 규칙은 검색(JdbcComplexSearchRepository)과 같다.
     * 검색 결과에서 본 주소와 리포트의 주소가 달라지지 않게 하려고 맞췄다.
     */
    @Override
    public Optional<Row> find(long groupId) {
        return jdbc.sql("""
                        SELECT g.id, g.name, g.sgg_code, rep.umd_name, rep.jibun, rep.road_address, rep.build_year
                        FROM complex_group g
                        CROSS JOIN LATERAL (
                            SELECT c.umd_name, c.jibun, c.road_address, c.build_year
                            FROM complex c
                            LEFT JOIN apt_trade t ON t.complex_id = c.id AND NOT t.cancelled
                            WHERE c.group_id = g.id
                            GROUP BY c.id
                            ORDER BY count(t.id) DESC, c.id
                            LIMIT 1
                        ) rep
                        WHERE g.id = :id
                        """)
                .param("id", groupId)
                .query((rs, rowNum) -> new Row(
                        rs.getLong("id"),
                        rs.getString("name"),
                        rs.getString("sgg_code"),
                        rs.getString("umd_name"),
                        rs.getString("jibun"),
                        rs.getString("road_address"),
                        rs.getObject("build_year", Integer.class)))
                .optional();
    }
}
