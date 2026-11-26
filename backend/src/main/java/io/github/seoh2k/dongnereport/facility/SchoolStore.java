package io.github.seoh2k.dongnereport.facility;

import java.sql.Date;
import java.sql.Types;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 학교 표 적재 */
@Repository
public class SchoolStore {

    private static final int BATCH_SIZE = 1000;

    private final JdbcTemplate jdbc;

    public SchoolStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * 학교 표 전체를 파일 내용으로 바꾼다. 한 트랜잭션이라 중간에 실패하면 이전 내용이 그대로 남는다.
     * 같은 파일을 여러 번 적재해도 결과가 같다. 파일에서 사라진 학교(폐교 등)도 표에서 빠진다.
     */
    @Transactional
    public int replaceAll(List<SchoolRecord> schools) {
        jdbc.update("DELETE FROM school");
        jdbc.batchUpdate("""
                        INSERT INTO school (school_id, name, level, branch, road_address, location, base_date)
                        VALUES (?, ?, ?, ?, ?, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography, ?)
                        ON CONFLICT (school_id) DO NOTHING
                        """,
                schools, BATCH_SIZE, (ps, school) -> {
                    ps.setString(1, school.schoolId());
                    ps.setString(2, school.name());
                    ps.setString(3, school.level().name());
                    ps.setBoolean(4, school.branch());
                    ps.setString(5, school.roadAddress());
                    ps.setDouble(6, school.location().lng());
                    ps.setDouble(7, school.location().lat());
                    if (school.baseDate() == null) {
                        ps.setNull(8, Types.DATE);
                    } else {
                        ps.setDate(8, Date.valueOf(school.baseDate()));
                    }
                });
        Integer count = jdbc.queryForObject("SELECT count(*) FROM school", Integer.class);
        return count == null ? 0 : count;
    }
}
