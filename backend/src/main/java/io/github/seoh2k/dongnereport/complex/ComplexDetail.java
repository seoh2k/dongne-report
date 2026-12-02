package io.github.seoh2k.dongnereport.complex;

import io.github.seoh2k.dongnereport.common.GeoPoint;

/**
 * 리포트 맨 위의 단지 기본 정보. id는 단지 묶음(complex_group)의 id다.
 *
 * @param roadAddress    시도와 시군구를 붙인 주소. 도로명이 없으면 법정동과 지번으로 쓴다.
 * @param info           K-apt 단지 정보. 묶음의 건물들이 하나의 K-apt 단지로 연결될 때만 있고, 아니면 null이다(결정 011).
 * @param location       묶음에서 거래가 가장 많은 건물의 좌표(결정 006). 아직 변환하지 못했으면 null이다.
 */
public record ComplexDetail(
        long id,
        String name,
        String roadAddress,
        Integer buildYear,
        ComplexInfo info,
        GeoPoint location) {
}
