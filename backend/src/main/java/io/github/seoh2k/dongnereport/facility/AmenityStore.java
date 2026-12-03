package io.github.seoh2k.dongnereport.facility;

import java.sql.Date;
import java.sql.Types;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 생활시설 표 적재 */
@Repository
public class AmenityStore {

    private static final int BATCH_SIZE = 1000;

    private final JdbcTemplate jdbc;

    public AmenityStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * 한 출처의 줄을 모두 파일 내용으로 바꾼다. 한 트랜잭션이라 중간에 실패하면 이전 내용이 남는다.
     * 같은 파일을 여러 번 적재해도 결과가 같고, 파일에서 사라진 곳(폐업 등)은 표에서도 빠진다.
     * 같은 번호가 두 번 나오면 처음 것만 넣는다.
     */
    @Transactional
    public int replaceSource(AmenitySource source, List<AmenityRecord> records) {
        jdbc.update("DELETE FROM amenity WHERE source = ?", source.name());
        jdbc.batchUpdate("""
                        INSERT INTO amenity (source, source_id, kind, detail, name, location, area_m2, base_date)
                        VALUES (?, ?, ?, ?, ?, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography, ?, ?)
                        ON CONFLICT (source, source_id) DO NOTHING
                        """,
                records, BATCH_SIZE, (ps, record) -> {
                    ps.setString(1, source.name());
                    ps.setString(2, record.sourceId());
                    ps.setString(3, record.kind().name());
                    ps.setString(4, record.detail());
                    ps.setString(5, record.name());
                    ps.setDouble(6, record.location().lng());
                    ps.setDouble(7, record.location().lat());
                    if (record.areaM2() == null) {
                        ps.setNull(8, Types.NUMERIC);
                    } else {
                        ps.setDouble(8, record.areaM2());
                    }
                    if (record.baseDate() == null) {
                        ps.setNull(9, Types.DATE);
                    } else {
                        ps.setDate(9, Date.valueOf(record.baseDate()));
                    }
                });
        Integer count = jdbc.queryForObject("SELECT count(*) FROM amenity WHERE source = ?", Integer.class,
                source.name());
        return count == null ? 0 : count;
    }
}
