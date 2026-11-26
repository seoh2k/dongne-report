package io.github.seoh2k.dongnereport.complex;

import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import io.github.seoh2k.dongnereport.common.GeoPoint;

@Repository
public class JdbcComplexDetailRepository implements ComplexDetailRepository {

    private final JdbcClient jdbc;

    public JdbcComplexDetailRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * 대표 건물을 고르는 규칙은 검색(JdbcComplexSearchRepository)과 같다.
     * 검색 결과에서 본 주소와 리포트의 주소가 달라지지 않게 하려고 맞췄다.
     * 좌표도 같은 대표 건물의 것을 쓴다(결정 006). 만료된 좌표도 보여준다. 갱신은 배치가 한다.
     */
    @Override
    public Optional<Row> find(long groupId) {
        return jdbc.sql("""
                        SELECT g.id, g.name, g.sgg_code, rep.umd_name, rep.jibun, rep.road_address, rep.build_year,
                               ST_Y(l.location::geometry) AS lat, ST_X(l.location::geometry) AS lng
                        FROM complex_group g
                        CROSS JOIN LATERAL (
                            SELECT c.id, c.umd_name, c.jibun, c.road_address, c.build_year
                            FROM complex c
                            LEFT JOIN apt_trade t ON t.complex_id = c.id AND NOT t.cancelled
                            WHERE c.group_id = g.id
                            GROUP BY c.id
                            ORDER BY count(t.id) DESC, c.id
                            LIMIT 1
                        ) rep
                        LEFT JOIN complex_location l ON l.complex_id = rep.id
                        WHERE g.id = :id
                        """)
                .param("id", groupId)
                .query((rs, rowNum) -> {
                    Double lat = rs.getObject("lat", Double.class);
                    Double lng = rs.getObject("lng", Double.class);
                    return new Row(
                            rs.getLong("id"),
                            rs.getString("name"),
                            rs.getString("sgg_code"),
                            rs.getString("umd_name"),
                            rs.getString("jibun"),
                            rs.getString("road_address"),
                            rs.getObject("build_year", Integer.class),
                            lat == null || lng == null ? null : new GeoPoint(lat, lng));
                })
                .optional();
    }
}
