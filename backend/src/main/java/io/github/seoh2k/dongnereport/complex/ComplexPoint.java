package io.github.seoh2k.dongnereport.complex;

/** 첫 화면 지도에 찍을 단지 하나. id는 단지 묶음(complex_group)의 id다. */
public record ComplexPoint(long id, String name, double lat, double lng) {
}
