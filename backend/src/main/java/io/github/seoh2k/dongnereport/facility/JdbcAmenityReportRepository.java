package io.github.seoh2k.dongnereport.facility;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import io.github.seoh2k.dongnereport.common.GeoPoint;

@Repository
public class JdbcAmenityReportRepository implements AmenityReportRepository {

    private static final String ORIGIN = """
            WITH origin AS (
                SELECT ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography AS location
            )
            """;

    private final JdbcClient jdbc;

    public JdbcAmenityReportRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean groupExists(long groupId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM complex_group WHERE id = :id)")
                .param("id", groupId)
                .query(Boolean.class)
                .single();
    }

    /** 대표 건물을 고르는 규칙은 학교, 교통과 같다 */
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

    @Override
    public List<CountRow> countWithin(GeoPoint origin, int radiusM) {
        return jdbc.sql(ORIGIN + """
                        SELECT a.kind, a.detail, count(*)::int AS cnt
                        FROM amenity a, origin o
                        WHERE ST_DWithin(a.location, o.location, :radius)
                        GROUP BY a.kind, a.detail
                        """)
                .param("lat", origin.lat())
                .param("lng", origin.lng())
                .param("radius", radiusM)
                .query((rs, rowNum) -> new CountRow(
                        AmenityKind.valueOf(rs.getString("kind")), rs.getString("detail"), rs.getInt("cnt")))
                .list();
    }

    @Override
    public Map<AmenityKind, AmenityReport.Place> findNearest(GeoPoint origin, int radiusM) {
        Map<AmenityKind, AmenityReport.Place> nearest = new EnumMap<>(AmenityKind.class);
        jdbc.sql(ORIGIN + """
                        SELECT DISTINCT ON (a.kind)
                               a.kind, a.name, a.source, a.detail, a.area_m2,
                               round(ST_Distance(a.location, o.location))::int AS distance_m,
                               ST_Y(a.location::geometry) AS lat, ST_X(a.location::geometry) AS lng
                        FROM amenity a, origin o
                        WHERE ST_DWithin(a.location, o.location, :radius)
                        ORDER BY a.kind, ST_Distance(a.location, o.location), a.id
                        """)
                .param("lat", origin.lat())
                .param("lng", origin.lng())
                .param("radius", radiusM)
                .query((rs, rowNum) -> {
                    BigDecimal area = rs.getBigDecimal("area_m2");
                    // 상가의 detail은 업종 코드라 화면에 내보내지 않는다.
                    boolean park = AmenitySource.PARK.name().equals(rs.getString("source"));
                    nearest.put(AmenityKind.valueOf(rs.getString("kind")), new AmenityReport.Place(
                            rs.getString("name"),
                            park ? rs.getString("detail") : null,
                            area == null ? null : area.doubleValue(),
                            rs.getInt("distance_m"),
                            rs.getDouble("lat"),
                            rs.getDouble("lng")));
                    return null;
                })
                .list();
        return nearest;
    }

    @Override
    public Map<AmenitySource, LocalDate> findBaseDates() {
        Map<AmenitySource, LocalDate> dates = new EnumMap<>(AmenitySource.class);
        jdbc.sql("SELECT source, max(base_date) AS base_date FROM amenity GROUP BY source")
                .query((rs, rowNum) -> {
                    LocalDate date = rs.getObject("base_date", LocalDate.class);
                    if (date != null) {
                        dates.put(AmenitySource.valueOf(rs.getString("source")), date);
                    }
                    return null;
                })
                .list();
        return dates;
    }
}
