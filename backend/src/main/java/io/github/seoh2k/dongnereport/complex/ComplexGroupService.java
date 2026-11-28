package io.github.seoh2k.dongnereport.complex;

import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 실거래 단지를 사용자에게 보여줄 단지(complex_group)에 묶는다. 결정 004 참고.
 * 같은 법정동에서 정리한 이름이 같으면 같은 묶음이고, 예외 표(complex_group_override)가 있으면 그것을 따른다.
 */
@Service
public class ComplexGroupService {

    private static final Logger log = LoggerFactory.getLogger(ComplexGroupService.class);

    private final JdbcClient jdbc;

    public ComplexGroupService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** 단지 하나의 묶음을 정해 연결하고 묶음 id를 돌려준다. 수집할 때 단지를 저장한 직후 부른다. */
    public long assign(long complexId, String aptSeq, String name, String sggCode, String umdName) {
        GroupTarget target = targetFor(aptSeq, name);
        long groupId = upsertGroup(sggCode, umdName, target);
        jdbc.sql("UPDATE complex SET group_id = :groupId WHERE id = :id AND group_id IS DISTINCT FROM :groupId")
                .param("groupId", groupId)
                .param("id", complexId)
                .update();
        // 새 묶음은 대표 건물이 없으므로 첫 건물을 우선 대표로 둔다. 정확한 대표는 수집이 끝나면 다시 계산한다.
        jdbc.sql("UPDATE complex_group SET representative_complex_id = :id WHERE id = :groupId AND representative_complex_id IS NULL")
                .param("id", complexId)
                .param("groupId", groupId)
                .update();
        return groupId;
    }

    /**
     * 묶음마다 대표 건물(해제되지 않은 거래가 가장 많은 건물, 결정 006)을 다시 계산해 저장한다.
     * 거래를 모두 세므로 요청마다 하지 않고, 수집이 끝날 때와 서버를 시작할 때 한 번 한다(결정 009).
     *
     * @return 대표 건물이 바뀐 묶음 수
     */
    @Transactional
    public int refreshRepresentatives() {
        int changed = jdbc.sql("""
                        UPDATE complex_group g
                        SET representative_complex_id = r.id
                        FROM (
                            SELECT DISTINCT ON (c.group_id) c.group_id, c.id
                            FROM complex c
                            LEFT JOIN apt_trade t ON t.complex_id = c.id AND NOT t.cancelled
                            WHERE c.group_id IS NOT NULL
                            GROUP BY c.group_id, c.id
                            ORDER BY c.group_id, count(t.id) DESC, c.id
                        ) r
                        WHERE g.id = r.group_id
                          AND g.representative_complex_id IS DISTINCT FROM r.id
                        """)
                .update();
        log.info("대표 건물 다시 계산: 바뀐 묶음 {}곳", changed);
        return changed;
    }

    /**
     * 모든 단지의 묶음을 다시 정한다. 이름 규칙이나 예외 표가 바뀐 뒤 서버를 시작하면 반영된다.
     * 여러 번 실행해도 결과가 같다.
     */
    @Transactional
    public RegroupResult regroupAll() {
        List<ComplexRow> complexes = jdbc.sql("SELECT id, apt_seq, name, sgg_code, umd_name FROM complex")
                .query(ComplexRow.class)
                .list();
        for (ComplexRow complex : complexes) {
            assign(complex.id(), complex.aptSeq(), complex.name(), complex.sggCode(), complex.umdName());
        }
        // 건물이 다른 묶음으로 옮겨 갔을 수 있으므로, 빈 묶음을 지우기 전에 대표 건물부터 맞춘다.
        refreshRepresentatives();
        int removed = jdbc.sql("""
                        DELETE FROM complex_group g
                        WHERE NOT EXISTS (SELECT 1 FROM complex c WHERE c.group_id = g.id)
                        """)
                .update();
        int groups = jdbc.sql("SELECT count(*) FROM complex_group").query(Integer.class).single();
        RegroupResult result = new RegroupResult(complexes.size(), groups, removed);
        log.info("단지 묶음 정리: 실거래 단지 {}곳 → 묶음 {}곳, 빈 묶음 {}곳 삭제",
                result.complexes(), result.groups(), result.removedEmptyGroups());
        return result;
    }

    private GroupTarget targetFor(String aptSeq, String name) {
        Optional<GroupTarget> override = jdbc.sql(
                        "SELECT group_key, name FROM complex_group_override WHERE apt_seq = :aptSeq")
                .param("aptSeq", aptSeq)
                .query(GroupTarget.class)
                .optional();
        return override.orElseGet(() -> {
            String displayName = ComplexNameNormalizer.displayName(name);
            return new GroupTarget(displayName, displayName);
        });
    }

    private long upsertGroup(String sggCode, String umdName, GroupTarget target) {
        return jdbc.sql("""
                        INSERT INTO complex_group (sgg_code, umd_name, group_key, name)
                        VALUES (:sggCode, :umdName, :groupKey, :name)
                        ON CONFLICT (sgg_code, umd_name, group_key) DO UPDATE SET
                            name = EXCLUDED.name,
                            updated_at = CASE WHEN complex_group.name = EXCLUDED.name
                                              THEN complex_group.updated_at ELSE now() END
                        RETURNING id
                        """)
                .param("sggCode", sggCode)
                .param("umdName", umdName)
                .param("groupKey", target.groupKey())
                .param("name", target.name())
                .query(Long.class)
                .single();
    }

    private record ComplexRow(long id, String aptSeq, String name, String sggCode, String umdName) {
    }

    private record GroupTarget(String groupKey, String name) {
    }

    public record RegroupResult(int complexes, int groups, int removedEmptyGroups) {
    }
}
