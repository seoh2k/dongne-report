package io.github.seoh2k.dongnereport.complex;

import java.time.Instant;
import java.sql.Timestamp;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import io.github.seoh2k.dongnereport.external.kapt.KaptInfo;
import io.github.seoh2k.dongnereport.external.kapt.KaptListItem;

/**
 * K-apt 단지 정보를 저장하고 실거래 단지에 연결한다. 외부 호출은 하지 않는다.
 */
@Repository
public class KaptComplexStore {

    private final JdbcClient jdbc;

    public KaptComplexStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** 단지 목록의 코드와 이름을 넣는다. 이미 있으면 이름과 법정동 코드만 고친다. */
    @Transactional
    public void upsertListed(List<KaptListItem> items) {
        for (KaptListItem item : items) {
            jdbc.sql("""
                            INSERT INTO kapt_complex (kapt_code, name, sgg_code, bjd_code)
                            VALUES (:code, :name, :sgg, :bjd)
                            ON CONFLICT (kapt_code) DO UPDATE
                            SET name = EXCLUDED.name, sgg_code = EXCLUDED.sgg_code, bjd_code = EXCLUDED.bjd_code,
                                updated_at = now()
                            WHERE (kapt_complex.name, kapt_complex.bjd_code) IS DISTINCT FROM (EXCLUDED.name, EXCLUDED.bjd_code)
                            """)
                    .param("code", item.kaptCode())
                    .param("name", item.name())
                    .param("sgg", item.bjdCode().substring(0, 5))
                    .param("bjd", item.bjdCode())
                    .update();
        }
    }

    /** 아직 정보를 받지 않았거나 staleBefore보다 오래된 단지. 오래된 것부터 limit개. */
    public List<String> findCodesToRefresh(List<String> sggCodes, Instant staleBefore, int limit) {
        if (sggCodes.isEmpty() || limit <= 0) {
            return List.of();
        }
        return jdbc.sql("""
                        SELECT kapt_code FROM kapt_complex
                        WHERE sgg_code IN (:sgg)
                          AND (info_fetched_at IS NULL OR info_fetched_at < :staleBefore)
                        ORDER BY info_fetched_at NULLS FIRST, kapt_code
                        LIMIT :limit
                        """)
                .param("sgg", sggCodes)
                .param("staleBefore", Timestamp.from(staleBefore))
                .param("limit", limit)
                .query(String.class)
                .list();
    }

    @Transactional
    public void saveInfo(KaptInfo info, Instant fetchedAt) {
        KaptAddress.Jibun jibun = KaptAddress.jibun(info.address()).orElse(null);
        jdbc.sql("""
                        UPDATE kapt_complex
                        SET umd_name = :umd, jibun = :jibun, road_address = :road,
                            household_count = :households, building_count = :buildings, top_floor = :topFloor,
                            approval_date = :approvalDate, heating = :heating, hall_type = :hallType,
                            parking_ground = :parkingGround, parking_underground = :parkingUnderground,
                            info_fetched_at = :fetchedAt, updated_at = now()
                        WHERE kapt_code = :code
                        """)
                .param("umd", jibun == null ? null : jibun.umdName())
                .param("jibun", jibun == null ? null : jibun.jibun())
                .param("road", KaptAddress.road(info.roadAddress()).orElse(null))
                .param("households", info.householdCount())
                .param("buildings", info.buildingCount())
                .param("topFloor", info.topFloor())
                .param("approvalDate", info.approvalDate())
                .param("heating", info.heating())
                .param("hallType", info.hallType())
                .param("parkingGround", info.parkingGround())
                .param("parkingUnderground", info.parkingUnderground())
                .param("fetchedAt", Timestamp.from(fetchedAt))
                .param("code", info.kaptCode())
                .update();
    }

    /** 목록에는 있지만 정보가 비어 있는 단지. 다음 갱신 주기까지 다시 묻지 않도록 받은 시각만 남긴다. */
    @Transactional
    public void markMissing(String kaptCode, Instant fetchedAt) {
        jdbc.sql("UPDATE kapt_complex SET info_fetched_at = :fetchedAt, updated_at = now() WHERE kapt_code = :code")
                .param("fetchedAt", Timestamp.from(fetchedAt))
                .param("code", kaptCode)
                .update();
    }

    /**
     * 모든 실거래 단지의 연결을 다시 계산한다(결정 002).
     * 같은 시군구에서 법정동과 지번이 같거나 도로명 주소가 같은 K-apt 단지가 후보다.
     * 후보가 하나면 LINKED, 여럿이면 AMBIGUOUS로 두고 연결하지 않는다. 없으면 NONE이다.
     *
     * @return 연결된(LINKED) 실거래 단지 수
     */
    @Transactional
    public int relinkAll() {
        jdbc.sql("""
                        UPDATE complex c
                        SET kapt_code = x.code, link_status = x.status, updated_at = now()
                        FROM (
                            SELECT c.id,
                                   CASE WHEN count(DISTINCT k.kapt_code) = 1 THEN min(k.kapt_code) END AS code,
                                   CASE count(DISTINCT k.kapt_code) WHEN 0 THEN 'NONE' WHEN 1 THEN 'LINKED'
                                        ELSE 'AMBIGUOUS' END AS status
                            FROM complex c
                            LEFT JOIN kapt_complex k
                                   ON k.sgg_code = c.sgg_code
                                  AND ((k.umd_name = c.umd_name AND k.jibun = c.jibun)
                                       OR k.road_address = c.road_address)
                            GROUP BY c.id
                        ) x
                        WHERE x.id = c.id
                          AND (c.kapt_code IS DISTINCT FROM x.code OR c.link_status <> x.status)
                        """)
                .update();
        return jdbc.sql("SELECT count(*) FROM complex WHERE link_status = 'LINKED'").query(Integer.class).single();
    }
}
