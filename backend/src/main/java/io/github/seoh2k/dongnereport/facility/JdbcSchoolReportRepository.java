package io.github.seoh2k.dongnereport.facility;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import io.github.seoh2k.dongnereport.common.GeoPoint;

@Repository
public class JdbcSchoolReportRepository implements SchoolReportRepository {

    private final JdbcClient jdbc;

    public JdbcSchoolReportRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean groupExists(long groupId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM complex_group WHERE id = :id)")
                .param("id", groupId)
                .query(Boolean.class)
                .single();
    }

    /** 대표 건물을 고르는 규칙은 검색, 기본 정보와 같다. 좌표가 없는 건물이 대표면 다른 건물 좌표로 바꾸지 않는다. */
    @Override
    public Optional<GeoPoint> findGroupLocation(long groupId) {
        return jdbc.sql("""
                        SELECT ST_Y(l.location::geometry) AS lat, ST_X(l.location::geometry) AS lng
                        FROM (
                            SELECT c.id
                            FROM complex c
                            LEFT JOIN apt_trade t ON t.complex_id = c.id AND NOT t.cancelled
                            WHERE c.group_id = :groupId
                            GROUP BY c.id
                            ORDER BY count(t.id) DESC, c.id
                            LIMIT 1
                        ) rep
                        JOIN complex_location l ON l.complex_id = rep.id
                        """)
                .param("groupId", groupId)
                .query((rs, rowNum) -> new GeoPoint(rs.getDouble("lat"), rs.getDouble("lng")))
                .optional();
    }

    /**
     * geography 타입이라 ST_DWithin과 ST_Distance가 미터 단위다. ST_DWithin은 공간 인덱스를 쓴다.
     * 거리가 같으면 학교ID 순서로 정해서 결과가 요청마다 바뀌지 않게 한다.
     */
    @Override
    public List<Row> findNearby(GeoPoint origin, int radiusM, int perLevel) {
        return jdbc.sql("""
                        WITH origin AS (
                            SELECT ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography AS location
                        ),
                        ranked AS (
                            SELECT s.level, s.name,
                                   ST_Distance(s.location, o.location) AS distance_m,
                                   ST_Y(s.location::geometry) AS lat, ST_X(s.location::geometry) AS lng,
                                   row_number() OVER (
                                       PARTITION BY s.level
                                       ORDER BY ST_Distance(s.location, o.location), s.school_id
                                   ) AS rank_in_level
                            FROM school s, origin o
                            WHERE ST_DWithin(s.location, o.location, :radius)
                        )
                        SELECT level, name, round(distance_m)::int AS distance_m, lat, lng
                        FROM ranked
                        WHERE rank_in_level <= :perLevel
                        ORDER BY level, rank_in_level
                        """)
                .param("lat", origin.lat())
                .param("lng", origin.lng())
                .param("radius", radiusM)
                .param("perLevel", perLevel)
                .query((rs, rowNum) -> new Row(
                        SchoolLevel.valueOf(rs.getString("level")),
                        rs.getString("name"),
                        rs.getInt("distance_m"),
                        rs.getDouble("lat"),
                        rs.getDouble("lng")))
                .list();
    }

    /** max()는 행이 없으면 null 한 줄을 돌려주는데 JdbcClient는 null 결과를 받지 않아서, 행이 없을 수 있는 쿼리로 쓴다. */
    @Override
    public Optional<LocalDate> findBaseDate() {
        return jdbc.sql("SELECT base_date FROM school WHERE base_date IS NOT NULL ORDER BY base_date DESC LIMIT 1")
                .query((rs, rowNum) -> rs.getObject(1, LocalDate.class))
                .optional();
    }
}
