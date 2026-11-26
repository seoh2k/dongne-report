package io.github.seoh2k.dongnereport.facility;

import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import io.github.seoh2k.dongnereport.common.GeoPoint;

/** 버스정류장 저장과 수집 기준 좌표 조회 */
@Repository
public class BusStopStore {

    private static final int BATCH_SIZE = 500;

    private final JdbcTemplate jdbc;

    public BusStopStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * 정류장을 받아 올 기준 좌표. 단지 묶음마다 대표 건물의 좌표(결정 006)이고, 같은 좌표는 한 번만 부른다.
     * 좌표가 없는 묶음은 빠진다. 리포트에서도 거리를 잴 수 없는 묶음이다.
     */
    public List<GeoPoint> findGroupOrigins() {
        return jdbc.query("""
                        SELECT DISTINCT ST_Y(l.location::geometry) AS lat, ST_X(l.location::geometry) AS lng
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
                        ORDER BY lat, lng
                        """,
                (rs, rowNum) -> new GeoPoint(rs.getDouble("lat"), rs.getDouble("lng")));
    }

    /**
     * 정류장을 넣거나 고친다. 같은 정류장이 여러 단지의 응답에 나와도 한 줄만 남고, 마지막으로 본 시각이 갱신된다.
     * 정류장은 지우지 않는다. 조회할 때 오래 다시 보이지 않은 정류장을 뺀다(결정 007).
     */
    public void upsert(List<BusStop> stops, Instant fetchedAt) {
        if (stops.isEmpty()) {
            return;
        }
        Timestamp at = Timestamp.from(fetchedAt);
        jdbc.batchUpdate("""
                        INSERT INTO bus_stop (node_id, name, city_code, location, fetched_at)
                        VALUES (?, ?, ?, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography, ?)
                        ON CONFLICT (node_id) DO UPDATE SET
                            name = EXCLUDED.name,
                            city_code = EXCLUDED.city_code,
                            location = EXCLUDED.location,
                            fetched_at = EXCLUDED.fetched_at
                        """,
                stops, BATCH_SIZE, (ps, stop) -> {
                    ps.setString(1, stop.nodeId());
                    ps.setString(2, stop.name());
                    if (stop.cityCode() == null) {
                        ps.setNull(3, Types.INTEGER);
                    } else {
                        ps.setInt(3, stop.cityCode());
                    }
                    ps.setDouble(4, stop.location().lng());
                    ps.setDouble(5, stop.location().lat());
                    ps.setTimestamp(6, at);
                });
    }

    /** 검증을 마친 정류장 한 곳 */
    public record BusStop(String nodeId, String name, Integer cityCode, GeoPoint location) {
    }
}
