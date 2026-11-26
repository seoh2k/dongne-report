package io.github.seoh2k.dongnereport.facility;

import java.sql.Date;
import java.sql.Types;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 역 표 적재 */
@Repository
public class StationStore {

    private static final int BATCH_SIZE = 1000;

    private final JdbcTemplate jdbc;

    public StationStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** 역 표 전체를 파일 내용으로 바꾼다. 한 트랜잭션이라 중간에 실패하면 이전 내용이 그대로 남는다. */
    @Transactional
    public int replaceAll(List<StationRecord> stations) {
        jdbc.update("DELETE FROM station");
        jdbc.batchUpdate("""
                        INSERT INTO station (station_code, name, line_name, location, base_date)
                        VALUES (?, ?, ?, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography, ?)
                        """,
                stations, BATCH_SIZE, (ps, station) -> {
                    ps.setString(1, station.stationCode());
                    ps.setString(2, station.name());
                    ps.setString(3, station.lineName());
                    ps.setDouble(4, station.location().lng());
                    ps.setDouble(5, station.location().lat());
                    if (station.baseDate() == null) {
                        ps.setNull(6, Types.DATE);
                    } else {
                        ps.setDate(6, Date.valueOf(station.baseDate()));
                    }
                });
        Integer count = jdbc.queryForObject("SELECT count(*) FROM station", Integer.class);
        return count == null ? 0 : count;
    }
}
