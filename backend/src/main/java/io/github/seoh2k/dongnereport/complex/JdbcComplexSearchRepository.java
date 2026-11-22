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
     * 단지가 수백 곳이라 인덱스 없이도 충분히 빠르다. 수도권으로 넓히면 pg_trgm 인덱스를 검토한다.
     */
    @Override
    public List<ComplexSearchResult> search(String keyword, int limit) {
        return jdbc.sql("""
                        SELECT g.id, g.name, g.umd_name AS dong_name, rep.road_address, rep.build_year
                        FROM complex_group g
                        CROSS JOIN LATERAL (
                            SELECT c.road_address, c.build_year
                            FROM complex c
                            LEFT JOIN apt_trade t ON t.complex_id = c.id AND NOT t.cancelled
                            WHERE c.group_id = g.id
                            GROUP BY c.id
                            ORDER BY count(t.id) DESC, c.id
                            LIMIT 1
                        ) rep
                        WHERE regexp_replace(g.name, '\\s', '', 'g') ILIKE :pattern ESCAPE '\\'
                           OR regexp_replace(g.umd_name, '\\s', '', 'g') ILIKE :pattern ESCAPE '\\'
                           OR EXISTS (
                               SELECT 1 FROM complex c
                               WHERE c.group_id = g.id
                                 AND regexp_replace(c.road_address, '\\s', '', 'g') ILIKE :pattern ESCAPE '\\'
                           )
                        ORDER BY g.name, g.id
                        LIMIT :limit
                        """)
                .param("pattern", "%" + escapeLike(keyword) + "%")
                .param("limit", limit)
                .query(ComplexSearchResult.class)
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
