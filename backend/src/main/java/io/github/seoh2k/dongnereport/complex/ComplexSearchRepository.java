package io.github.seoh2k.dongnereport.complex;

import java.util.List;

public interface ComplexSearchRepository {

    /**
     * 단지명, 동 이름, 도로명 주소 중 하나라도 keyword를 포함하는 단지를 단지명 가나다순으로 찾는다.
     *
     * @param keyword 공백을 모두 지운 2자 이상의 검색어. 서비스에서 정리해서 넘긴다.
     * @param limit   1 ~ 20
     */
    List<ComplexSearchResult> search(String keyword, int limit);
}
