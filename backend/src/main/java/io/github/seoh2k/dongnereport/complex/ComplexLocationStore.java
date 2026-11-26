package io.github.seoh2k.dongnereport.complex;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import io.github.seoh2k.dongnereport.common.GeoPoint;

/** 실거래 단지(건물) 좌표의 저장과 갱신 대상 조회 */
@Repository
public class ComplexLocationStore {

    private final JdbcClient jdbc;

    public ComplexLocationStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** 좌표가 아직 없거나 만료된 건물. 좌표가 없는 건물을 먼저 처리한다. */
    public List<Target> findTargets(Instant now) {
        return jdbc.sql("""
                        SELECT c.id, c.sgg_code, c.umd_name, c.jibun, c.road_address
                        FROM complex c
                        LEFT JOIN complex_location l ON l.complex_id = c.id
                        WHERE l.complex_id IS NULL OR l.expires_at <= :now
                        ORDER BY l.complex_id IS NOT NULL, c.id
                        """)
                .param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
                .query((rs, rowNum) -> new Target(
                        rs.getLong("id"),
                        rs.getString("sgg_code"),
                        rs.getString("umd_name"),
                        rs.getString("jibun"),
                        rs.getString("road_address")))
                .list();
    }

    /**
     * 좌표를 넣거나 바꾼다. 문장 하나라서 따로 트랜잭션을 묶지 않는다.
     * 같은 건물을 다시 저장해도 한 줄만 남는다.
     */
    public void save(long complexId, GeoPoint point, String source, String addressUsed,
                     Instant geocodedAt, Instant expiresAt) {
        jdbc.sql("""
                        INSERT INTO complex_location (complex_id, location, source, address_used, geocoded_at, expires_at)
                        VALUES (:id, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography,
                                :source, :address, :geocodedAt, :expiresAt)
                        ON CONFLICT (complex_id) DO UPDATE SET
                            location = EXCLUDED.location,
                            source = EXCLUDED.source,
                            address_used = EXCLUDED.address_used,
                            geocoded_at = EXCLUDED.geocoded_at,
                            expires_at = EXCLUDED.expires_at
                        """)
                .param("id", complexId)
                .param("lat", point.lat())
                .param("lng", point.lng())
                .param("source", source)
                .param("address", addressUsed)
                .param("geocodedAt", OffsetDateTime.ofInstant(geocodedAt, ZoneOffset.UTC))
                .param("expiresAt", OffsetDateTime.ofInstant(expiresAt, ZoneOffset.UTC))
                .update();
    }

    /** 좌표를 바꿀 건물 하나. 주소 조각은 complex 테이블의 값 그대로다. */
    public record Target(long complexId, String sggCode, String umdName, String jibun, String roadAddress) {

        /** 변환에 쓸 주소를 시도할 순서대로. 도로명을 먼저, 그다음 지번(결정 006). */
        public List<String> addressCandidates() {
            return Stream.of(
                            ComplexAddress.road(sggCode, roadAddress),
                            ComplexAddress.jibun(sggCode, umdName, jibun))
                    .flatMap(Optional::stream)
                    .toList();
        }

        /** 시군구 이름을 모르면 다른 지역의 같은 주소로 잘못 찾을 수 있어 변환하지 않는다. */
        public boolean regionKnown() {
            return RegionNames.of(sggCode).isPresent();
        }
    }
}
