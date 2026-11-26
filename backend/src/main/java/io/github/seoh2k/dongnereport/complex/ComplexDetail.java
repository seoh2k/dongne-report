package io.github.seoh2k.dongnereport.complex;

/**
 * 리포트 맨 위의 단지 기본 정보. id는 단지 묶음(complex_group)의 id다.
 *
 * @param roadAddress    시도와 시군구를 붙인 주소. 도로명이 없으면 법정동과 지번으로 쓴다.
 * @param householdCount 단지 목록과 연결되지 않았으면 null. 아직 단지 목록을 수집하지 않아 지금은 항상 null이다.
 * @param location       좌표가 없으면 null. 좌표 수집(결정 003) 전이라 지금은 항상 null이다.
 */
public record ComplexDetail(
        long id,
        String name,
        String roadAddress,
        Integer buildYear,
        Integer householdCount,
        Location location) {

    public record Location(double lat, double lng) {
    }
}
