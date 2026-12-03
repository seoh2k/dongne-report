package io.github.seoh2k.dongnereport.complex;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import io.github.seoh2k.dongnereport.IntegrationTest;

/**
 * 직접 구현할 검색 쿼리의 규칙. 이 테스트가 모두 통과하면 완성이다.
 * 테스트용 단지 이름 일부는 실제 단지가 아니다.
 */
@IntegrationTest
class JdbcComplexSearchRepositoryTest {

    @Autowired
    ComplexSearchRepository repository;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ComplexGroupService groupService;

    @BeforeEach
    void seed() {
        jdbc.sql("TRUNCATE apt_trade, complex, complex_group RESTART IDENTITY CASCADE").update();
        insert("41410-1", "래미안하이어스", "산본동", "금산로 91", 2010);
        insert("41410-2", "래미안 퍼스트하이", "당동", "당동로 10", 2015);
        insert("41410-3", "주공9단지금강", "산본동", "고산로517번길 20", 1993);
        insert("41410-4", "가야5단지주공", "금정동", null, 1993);
        insert("41410-5", "SK VIEW", "당정동", "당정역로 5", 2020);
        insert("41410-6", "산본e편한세상", "산본동", "군포로 100", 2008);
        insert("41410-7", "행복100%아파트", "부곡동", "부곡로 1", 2001);
        insert("41410-8", "대원칸타빌(102동)", "당정동", "당정역로76번길 8", 2009);
        insert("41410-9", "대원칸타빌(103동)", "당정동", "당정역로64번길 9", 2009);
        groupService.regroupAll();
    }

    @Test
    void buildingsOfOneComplexAppearOnceWithCleanedName() {
        assertThat(names(repository.search("대원칸타빌", 10))).containsExactly("대원칸타빌");
    }

    @Test
    void findsGroupByAnyMemberRoadAddress() {
        assertThat(names(repository.search("당정역로64번길", 10))).containsExactly("대원칸타빌");
    }

    @Test
    void buildingNumberIsNotExposedInName() {
        assertThat(repository.search("102동", 10)).isEmpty();
    }

    @Test
    void findsByPartOfName() {
        assertThat(names(repository.search("하이어스", 10))).containsExactly("래미안하이어스");
    }

    @Test
    void ignoresSpacesInName() {
        assertThat(names(repository.search("래미안퍼스트", 10))).containsExactly("래미안 퍼스트하이");
    }

    @Test
    void findsByDongNameSortedByName() {
        assertThat(names(repository.search("산본동", 10)))
                .containsExactly("래미안하이어스", "산본e편한세상", "주공9단지금강");
    }

    @Test
    void findsByRoadAddressIgnoringSpaces() {
        assertThat(names(repository.search("금산로91", 10))).containsExactly("래미안하이어스");
    }

    @Test
    void ignoresLetterCase() {
        assertThat(names(repository.search("skview", 10))).containsExactly("SK VIEW");
    }

    @Test
    void complexWithoutRoadAddressCanBeFound() {
        List<ComplexSearchResult> results = repository.search("가야5단지", 10);

        assertThat(names(results)).containsExactly("가야5단지주공");
        assertThat(results.get(0).roadAddress()).isNull();
    }

    @Test
    void appliesLimitAfterSorting() {
        assertThat(names(repository.search("래미안", 1))).containsExactly("래미안 퍼스트하이");
    }

    @Test
    void underscoreIsMatchedLiterally() {
        // _를 그대로 LIKE에 넣으면 "아무 한 글자"가 되어 "래미안"이 찾아진다.
        assertThat(repository.search("래_안", 10)).isEmpty();
    }

    @Test
    void percentIsMatchedLiterally() {
        // %를 그대로 LIKE에 넣으면 "아무 글자들"이 되어 모든 단지가 찾아진다.
        assertThat(repository.search("%%", 10)).isEmpty();
        assertThat(names(repository.search("0%아파", 10))).containsExactly("행복100%아파트");
    }

    @Test
    void returnsAllFields() {
        ComplexSearchResult result = repository.search("하이어스", 10).get(0);

        assertThat(result.id()).isPositive();
        assertThat(result.name()).isEqualTo("래미안하이어스");
        assertThat(result.regionName()).isEqualTo("군포시");
        assertThat(result.dongName()).isEqualTo("산본동");
        assertThat(result.roadAddress()).isEqualTo("금산로 91");
        assertThat(result.buildYear()).isEqualTo(2010);
    }

    @Test
    void exactNameComesFirstThenPrefixThenContainsThenAddressOnly() {
        insert("41410-10", "동탄시범다은마을", "반송동", "메타폴리스로 22", 2007);
        insert("41410-11", "은마", "대치동", "삼성로 212", 1979);
        insert("41410-12", "은마타운", "대치동", "삼성로 1", 1990);
        insert("41410-13", "주공", "은마동", "은마로 1", 1990);
        groupService.regroupAll();

        assertThat(names(repository.search("은마", 10)))
                .containsExactly("은마", "은마타운", "동탄시범다은마을", "주공");
    }

    @Test
    void exactMatchIgnoresSpacesAndCase() {
        assertThat(names(repository.search("skview", 10))).first().isEqualTo("SK VIEW");
    }

    private void insert(String aptSeq, String name, String dong, String road, int buildYear) {
        jdbc.sql("""
                        INSERT INTO complex (apt_seq, name, sgg_code, umd_name, road_address, build_year)
                        VALUES (:aptSeq, :name, '41410', :dong, :road, :buildYear)
                        """)
                .param("aptSeq", aptSeq)
                .param("name", name)
                .param("dong", dong)
                .param("road", road)
                .param("buildYear", buildYear)
                .update();
    }

    private static List<String> names(List<ComplexSearchResult> results) {
        return results.stream().map(ComplexSearchResult::name).toList();
    }
}
