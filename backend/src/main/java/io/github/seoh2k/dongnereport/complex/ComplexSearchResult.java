package io.github.seoh2k.dongnereport.complex;

/**
 * 단지 검색 결과 한 줄. id는 사용자에게 보여주는 단지 묶음(complex_group)의 id다.
 * 도로명과 준공연도는 묶음에서 거래가 가장 많은 건물의 값이다.
 */
public record ComplexSearchResult(
        long id,
        String name,
        String dongName,
        String roadAddress,
        Integer buildYear) {
}
