package io.github.seoh2k.dongnereport.complex;

import java.util.ArrayList;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * 지도 범위 안 단지 묶음의 위치(결정 008, 009).
 * 좌표는 묶음의 대표 건물 좌표다(결정 006). 대표 건물의 좌표가 아직 없는 묶음은 빼고, 다른 건물 좌표로 바꾸지 않는다.
 *
 * <p>서울·경기 단지는 수만 곳이라 한 번에 보내지 않는다. 범위 안 단지가 많으면 범위를 격자로 나눠
 * 같은 칸의 단지를 숫자 하나로 묶는다. 묶음 계산은 DB에서 해서 브라우저로는 수십 개만 보낸다.
 */
@Repository
public class ComplexPointRepository {

    /** 범위 안 단지가 이보다 많으면 묶는다. 이 정도면 핀이 겹쳐도 화면이 버틴다 */
    static final int MAX_INDIVIDUAL = 300;
    /** 묶을 때 범위의 가로를 이만큼 나눈다. 세로는 범위의 비율에 맞춘다 */
    static final int GRID_COLUMNS = 8;

    private static final String IN_BOUNDS = """
            FROM complex_group g
            JOIN complex_location l ON l.complex_id = g.representative_complex_id
            WHERE l.location && ST_MakeEnvelope(:swLng, :swLat, :neLng, :neLat, 4326)::geography
            """;

    private final JdbcClient jdbc;

    public ComplexPointRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public ComplexMapView findIn(MapBounds bounds) {
        int total = bind(jdbc.sql("SELECT count(*) " + IN_BOUNDS), bounds).query(Integer.class).single();
        if (total <= MAX_INDIVIDUAL) {
            List<ComplexPoint> points = bind(jdbc.sql("""
                            SELECT g.id, g.name, ST_Y(l.location::geometry) AS lat, ST_X(l.location::geometry) AS lng
                            """ + IN_BOUNDS + " ORDER BY g.id"), bounds)
                    .query(ComplexPoint.class)
                    .list();
            return new ComplexMapView(points, List.of());
        }
        return clustered(bounds);
    }

    private ComplexMapView clustered(MapBounds bounds) {
        double cellLng = bounds.lngSpan() / GRID_COLUMNS;
        int rows = Math.max(1, (int) Math.round(GRID_COLUMNS * bounds.latSpan() / bounds.lngSpan()));
        double cellLat = bounds.latSpan() / rows;
        List<Cell> cells = bind(jdbc.sql("""
                        SELECT count(*) AS count,
                               avg(ST_Y(l.location::geometry)) AS lat,
                               avg(ST_X(l.location::geometry)) AS lng,
                               min(g.id) AS first_id
                        """ + IN_BOUNDS + """
                        GROUP BY floor((ST_X(l.location::geometry) - :swLng) / :cellLng),
                                 floor((ST_Y(l.location::geometry) - :swLat) / :cellLat)
                        """), bounds)
                .param("cellLng", cellLng)
                .param("cellLat", cellLat)
                .query(Cell.class)
                .list();

        List<ComplexCluster> clusters = new ArrayList<>();
        List<Long> singles = new ArrayList<>();
        for (Cell cell : cells) {
            if (cell.count() == 1) {
                singles.add(cell.firstId());
            } else {
                clusters.add(new ComplexCluster(cell.count(), cell.lat(), cell.lng()));
            }
        }
        List<ComplexPoint> points = singles.isEmpty() ? List.of() : jdbc.sql("""
                        SELECT g.id, g.name, ST_Y(l.location::geometry) AS lat, ST_X(l.location::geometry) AS lng
                        FROM complex_group g
                        JOIN complex_location l ON l.complex_id = g.representative_complex_id
                        WHERE g.id IN (:ids)
                        ORDER BY g.id
                        """)
                .param("ids", singles)
                .query(ComplexPoint.class)
                .list();
        return new ComplexMapView(points, clusters);
    }

    private static JdbcClient.StatementSpec bind(JdbcClient.StatementSpec spec, MapBounds bounds) {
        return spec.param("swLat", bounds.swLat())
                .param("swLng", bounds.swLng())
                .param("neLat", bounds.neLat())
                .param("neLng", bounds.neLng());
    }

    private record Cell(int count, double lat, double lng, long firstId) {
    }
}
