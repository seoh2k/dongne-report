package io.github.seoh2k.dongnereport.complex;

/** 단지 검색 결과 한 줄 */
public record ComplexSearchResult(
        long id,
        String name,
        String dongName,
        String roadAddress,
        Integer buildYear) {
}
