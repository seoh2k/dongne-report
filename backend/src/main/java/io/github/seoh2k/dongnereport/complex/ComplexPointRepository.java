package io.github.seoh2k.dongnereport.complex;

import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * 지도에 찍을 모든 단지 묶음의 위치. 결정 006에 따라 묶음에서 거래가 가장 많은 건물의 좌표를 쓴다.
 * 단지 상세(JdbcComplexDetailRepository)와 같은 대표 건물 규칙이라, 지도의 점과 리포트의 좌표가 같다.
 * 대표 건물의 좌표가 아직 없는 묶음은 빼고, 다른 건물 좌표로 바꾸지 않는다.
 */
@Repository
public class ComplexPointRepository {

    private final JdbcClient jdbc;

    public ComplexPointRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public List<ComplexPoint> findAll() {
        return jdbc.sql("""
                        SELECT g.id, g.name, ST_Y(l.location::geometry) AS lat, ST_X(l.location::geometry) AS lng
                        FROM complex_group g
                        CROSS JOIN LATERAL (
                            SELECT c.id
                            FROM complex c
                            LEFT JOIN apt_trade t ON t.complex_id = c.id AND NOT t.cancelled
                            WHERE c.group_id = g.id
                            GROUP BY c.id
                            ORDER BY count(t.id) DESC, c.id
                            LIMIT 1
                        ) rep
                        JOIN complex_location l ON l.complex_id = rep.id
                        ORDER BY g.id
                        """)
                .query(ComplexPoint.class)
                .list();
    }
}
