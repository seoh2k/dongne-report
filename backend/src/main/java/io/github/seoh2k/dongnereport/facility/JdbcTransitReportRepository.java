package io.github.seoh2k.dongnereport.facility;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import io.github.seoh2k.dongnereport.common.GeoPoint;

@Repository
public class JdbcTransitReportRepository implements TransitReportRepository {

    private final JdbcClient jdbc;

    public JdbcTransitReportRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean groupExists(long groupId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM complex_group WHERE id = :id)")
                .param("id", groupId)
                .query(Boolean.class)
                .single();
    }

    /** 대표 건물을 고르는 규칙은 검색, 기본 정보, 학교와 같다. */
    @Override
    public Optional<GeoPoint> findGroupLocation(long groupId) {
        return jdbc.sql("""
                        SELECT ST_Y(l.location::geometry) AS lat, ST_X(l.location::geometry) AS lng
                        FROM complex_group g
                        JOIN complex_location l ON l.complex_id = g.representative_complex_id
                        WHERE g.id = :groupId
                        """)
                .param("groupId", groupId)
                .query((rs, rowNum) -> new GeoPoint(rs.getDouble("lat"), rs.getDouble("lng")))
                .optional();
    }

    /** 노선이 여러 개인 역은 노선마다 한 줄이라, 역 두 곳을 찾으려면 줄을 넉넉히 읽어 서비스에서 묶는다. */
    @Override
    public List<StationRow> findStations(GeoPoint origin, int radiusM, int limit) {
        return jdbc.sql("""
                        WITH origin AS (
                            SELECT ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography AS location
                        )
                        SELECT s.name, s.line_name, round(ST_Distance(s.location, o.location))::int AS distance_m,
                               ST_Y(s.location::geometry) AS lat, ST_X(s.location::geometry) AS lng
                        FROM station s, origin o
                        WHERE ST_DWithin(s.location, o.location, :radius)
                        ORDER BY ST_Distance(s.location, o.location), s.id
                        LIMIT :limit
                        """)
                .param("lat", origin.lat())
                .param("lng", origin.lng())
                .param("radius", radiusM)
                .param("limit", limit)
                .query((rs, rowNum) -> new StationRow(
                        rs.getString("name"),
                        rs.getString("line_name"),
                        rs.getInt("distance_m"),
                        rs.getDouble("lat"),
                        rs.getDouble("lng")))
                .list();
    }

    @Override
    public List<TransitReport.Stop> findBusStops(GeoPoint origin, int radiusM, Instant since) {
        return jdbc.sql("""
                        WITH origin AS (
                            SELECT ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography AS location
                        )
                        SELECT b.name, round(ST_Distance(b.location, o.location))::int AS distance_m,
                               ST_Y(b.location::geometry) AS lat, ST_X(b.location::geometry) AS lng
                        FROM bus_stop b, origin o
                        WHERE ST_DWithin(b.location, o.location, :radius)
                          -- 서울 파일 정류장은 다시 받지 않으므로 60일 규칙을 적용하지 않는다(결정 009).
                          AND (b.source = 'SEOUL_FILE' OR b.fetched_at >= :since)
                        ORDER BY ST_Distance(b.location, o.location), b.node_id
                        """)
                .param("lat", origin.lat())
                .param("lng", origin.lng())
                .param("radius", radiusM)
                .param("since", OffsetDateTime.ofInstant(since, ZoneOffset.UTC))
                .query((rs, rowNum) -> new TransitReport.Stop(
                        rs.getString("name"),
                        rs.getInt("distance_m"),
                        rs.getDouble("lat"),
                        rs.getDouble("lng")))
                .list();
    }

    /** max()는 행이 없으면 null 한 줄을 돌려주는데 JdbcClient는 null 결과를 받지 않아서, 행이 없을 수 있는 쿼리로 쓴다. */
    @Override
    public Optional<LocalDate> findStationBaseDate() {
        return jdbc.sql("SELECT base_date FROM station WHERE base_date IS NOT NULL ORDER BY base_date DESC LIMIT 1")
                .query((rs, rowNum) -> rs.getObject(1, LocalDate.class))
                .optional();
    }

    /**
     * 단지 주변 정류장의 기준일. 서울 파일 정류장은 파일 기준일(없으면 넣은 날), TAGO 정류장은 받은 날이다.
     * 주변에 정류장이 없으면 빈 값이다.
     */
    @Override
    public Optional<LocalDate> findBusBaseDateNear(GeoPoint origin, int radiusM, Instant since) {
        return jdbc.sql("""
                        WITH origin AS (
                            SELECT ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography AS location
                        )
                        SELECT CASE WHEN b.source = 'SEOUL_FILE' AND b.base_date IS NOT NULL THEN b.base_date
                                    ELSE (b.fetched_at AT TIME ZONE 'Asia/Seoul')::date END AS base_date
                        FROM bus_stop b, origin o
                        WHERE ST_DWithin(b.location, o.location, :radius)
                          AND (b.source = 'SEOUL_FILE' OR b.fetched_at >= :since)
                        ORDER BY base_date DESC
                        LIMIT 1
                        """)
                .param("lat", origin.lat())
                .param("lng", origin.lng())
                .param("radius", radiusM)
                .param("since", OffsetDateTime.ofInstant(since, ZoneOffset.UTC))
                .query((rs, rowNum) -> rs.getObject(1, LocalDate.class))
                .optional();
    }

    @Override
    public Optional<LocalDate> findBusBaseDate(Instant since) {
        return jdbc.sql("""
                        SELECT (fetched_at AT TIME ZONE 'Asia/Seoul')::date
                        FROM bus_stop
                        WHERE fetched_at >= :since
                        ORDER BY fetched_at DESC
                        LIMIT 1
                        """)
                .param("since", OffsetDateTime.ofInstant(since, ZoneOffset.UTC))
                .query((rs, rowNum) -> rs.getObject(1, LocalDate.class))
                .optional();
    }
}
