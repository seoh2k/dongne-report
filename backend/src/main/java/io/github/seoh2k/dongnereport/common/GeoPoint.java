package io.github.seoh2k.dongnereport.common;

/** 위도와 경도(WGS84). JSON으로는 {"lat": 37.36, "lng": 126.93}이 된다. */
public record GeoPoint(double lat, double lng) {

    /**
     * 대한민국과 주변 바다를 넉넉히 감싸는 범위. 이 밖의 좌표는 잘못 변환된 것으로 본다.
     * is나 get으로 시작하면 JSON 속성으로 나가므로 이름을 withinKorea로 했다.
     */
    public boolean withinKorea() {
        return lat >= 32.0 && lat <= 39.5 && lng >= 123.0 && lng <= 132.5;
    }
}
