package io.github.seoh2k.dongnereport.complex;

/**
 * 단지 검색 결과 한 줄. id는 사용자에게 보여주는 단지 묶음(complex_group)의 id다.
 * 도로명과 준공연도는 묶음에서 거래가 가장 많은 건물의 값이다.
 *
 * @param regionName 같은 이름의 동이나 단지를 구별하기 위한 짧은 시군구 이름. 예: 송파구, 수원시.
 *                   모르는 지역이면 null이다
 */
public record ComplexSearchResult(
        long id,
        String name,
        String regionName,
        String dongName,
        String roadAddress,
        Integer buildYear) {
}
