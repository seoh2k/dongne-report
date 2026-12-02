package io.github.seoh2k.dongnereport.complex;

import java.time.LocalDate;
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
     * K-apt 단지 정보는 묶음에서 연결된 건물들이 모두 같은 K-apt 단지일 때만 붙인다(결정 011).
     */
    @Override
    public Optional<Row> find(long groupId) {
        return jdbc.sql("""
                        SELECT g.id, g.name, g.sgg_code, rep.umd_name, rep.jibun, rep.road_address, rep.build_year,
                               ST_Y(l.location::geometry) AS lat, ST_X(l.location::geometry) AS lng,
                               k.kapt_code, k.household_count, k.building_count, k.top_floor, k.approval_date,
                               k.heating, k.hall_type, k.parking_ground, k.parking_underground,
                               (k.info_fetched_at AT TIME ZONE 'Asia/Seoul')::date AS info_base_date
                        FROM complex_group g
                        JOIN complex rep ON rep.id = g.representative_complex_id
                        LEFT JOIN complex_location l ON l.complex_id = rep.id
                        LEFT JOIN LATERAL (
                            SELECT min(m.kapt_code) AS kapt_code
                            FROM complex m
                            WHERE m.group_id = g.id AND m.link_status = 'LINKED'
                            HAVING count(DISTINCT m.kapt_code) = 1
                        ) linked ON true
                        LEFT JOIN kapt_complex k ON k.kapt_code = linked.kapt_code AND k.info_fetched_at IS NOT NULL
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
                            lat == null || lng == null ? null : new GeoPoint(lat, lng),
                            rs.getString("kapt_code") == null ? null : new ComplexInfo(
                                    rs.getObject("household_count", Integer.class),
                                    rs.getObject("building_count", Integer.class),
                                    rs.getObject("top_floor", Integer.class),
                                    rs.getObject("approval_date", LocalDate.class),
                                    rs.getString("heating"),
                                    rs.getString("hall_type"),
                                    ComplexInfo.sum(rs.getObject("parking_ground", Integer.class),
                                            rs.getObject("parking_underground", Integer.class)),
                                    rs.getObject("info_base_date", LocalDate.class)));
                })
                .optional();
    }
}
