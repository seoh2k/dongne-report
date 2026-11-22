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
     * 대상 컬럼의 공백을 지우고 ILIKE로 포함 검색한다. ILIKE는 영문 대소문자를 구분하지 않는다.
     * 단지가 221곳뿐이라 인덱스 없이도 충분히 빠르다. 수도권으로 넓히면 pg_trgm 인덱스를 검토한다.
     */
    @Override
    public List<ComplexSearchResult> search(String keyword, int limit) {
        return jdbc.sql("""
                        SELECT id, name, umd_name AS dong_name, road_address, build_year
                        FROM complex
                        WHERE regexp_replace(name, '\\s', '', 'g') ILIKE :pattern ESCAPE '\\'
                           OR regexp_replace(umd_name, '\\s', '', 'g') ILIKE :pattern ESCAPE '\\'
                           OR regexp_replace(road_address, '\\s', '', 'g') ILIKE :pattern ESCAPE '\\'
                        ORDER BY name, id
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
