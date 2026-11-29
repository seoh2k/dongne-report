package io.github.seoh2k.dongnereport.complex;

/**
 * 첫 화면의 "최근 거래가 많은 단지" 한 줄. id는 단지 묶음 id다.
 * 도로명과 준공연도는 대표 건물의 값이다(결정 006, 009).
 */
public record PopularComplex(
        long id,
        String name,
        String dongName,
        String roadAddress,
        Integer buildYear,
        int tradeCount) {
}
