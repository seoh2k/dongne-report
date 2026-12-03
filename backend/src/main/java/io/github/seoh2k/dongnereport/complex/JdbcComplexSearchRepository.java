package io.github.seoh2k.dongnereport.complex;

import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcComplexSearchRepository implements ComplexSearchRepository {

    private final JdbcClient jdbc;

    public JdbcComplexSearchRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * 사용자에게 보여주는 단지 묶음(complex_group) 단위로 찾는다. 결정 004 참고.
     * 묶음 이름, 법정동, 묶음에 속한 건물의 도로명 중 하나라도 맞으면 찾는다.
     * 대상 컬럼의 공백을 지우고 ILIKE로 포함 검색하며, ILIKE는 영문 대소문자를 구분하지 않는다.
     * 목록에 보여줄 도로명과 준공연도는 묶음에서 해제되지 않은 거래가 가장 많은 건물의 값을 쓴다.
     *
     * <p>순서는 일치 정도다: 이름이 검색어와 같음 → 이름이 검색어로 시작 → 이름에 포함 → 동이나 도로명만 맞음.
     * 같은 단계 안은 가나다순이다. 서울·경기로 넓히자 "은마"가 "동탄시범다은마을…" 뒤로 밀려서 바꿨다(2026-12-03).
     *
     * <p>묶음 약 1만 4천 곳(서울·경기)에서 인덱스 없이 응답이 약 40ms였다. 느려지면 pg_trgm 인덱스를 검토한다.
     */
    @Override
    public List<ComplexSearchResult> search(String keyword, int limit) {
        return jdbc.sql("""
                        SELECT g.id, g.name, g.sgg_code, g.umd_name AS dong_name, rep.road_address, rep.build_year
                        FROM complex_group g
                        JOIN complex rep ON rep.id = g.representative_complex_id
                        WHERE regexp_replace(g.name, '\\s', '', 'g') ILIKE :pattern ESCAPE '\\'
                           OR regexp_replace(g.umd_name, '\\s', '', 'g') ILIKE :pattern ESCAPE '\\'
                           OR EXISTS (
                               SELECT 1 FROM complex c
                               WHERE c.group_id = g.id
                                 AND regexp_replace(c.road_address, '\\s', '', 'g') ILIKE :pattern ESCAPE '\\'
                           )
                        ORDER BY CASE
                                     WHEN lower(regexp_replace(g.name, '\\s', '', 'g')) = lower(:keyword) THEN 0
                                     WHEN regexp_replace(g.name, '\\s', '', 'g') ILIKE :prefix ESCAPE '\\' THEN 1
                                     WHEN regexp_replace(g.name, '\\s', '', 'g') ILIKE :pattern ESCAPE '\\' THEN 2
                                     ELSE 3
                                 END,
                                 g.name, g.id
                        LIMIT :limit
                        """)
                .param("keyword", keyword)
                .param("prefix", escapeLike(keyword) + "%")
                .param("pattern", "%" + escapeLike(keyword) + "%")
                .param("limit", limit)
                .query((rs, rowNum) -> new ComplexSearchResult(
                        rs.getLong("id"),
                        rs.getString("name"),
                        RegionNames.shortName(rs.getString("sgg_code")).orElse(null),
                        rs.getString("dong_name"),
                        rs.getString("road_address"),
                        rs.getObject("build_year", Integer.class)))
                .list();
    }

    /**
     * LIKE에서 특별한 뜻이 있는 문자를 글자 그대로 찾게 만든다.
     * %는 "아무 글자들", _는 "아무 한 글자"라서 그대로 두면 사용자가 입력한 글자와 다른 결과가 나온다.
     * 이스케이프 문자인 \도 먼저 바꿔야 한다.
     */
    static String escapeLike(String value) {
        return value.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
