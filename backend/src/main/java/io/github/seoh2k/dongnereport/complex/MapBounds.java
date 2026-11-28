package io.github.seoh2k.dongnereport.complex;

import io.github.seoh2k.dongnereport.common.InvalidRequestException;

/** 지도에 보이는 범위. 남서쪽(왼쪽 아래)과 북동쪽(오른쪽 위) 꼭짓점이다. */
public record MapBounds(double swLat, double swLng, double neLat, double neLng) {

    /** 한 번에 조회할 수 있는 가장 넓은 범위(위도·경도 각도). 우리나라 전체보다 조금 넓다 */
    static final double MAX_SPAN_DEGREES = 8.0;

    public MapBounds {
        if (!inRange(swLat, -90, 90) || !inRange(neLat, -90, 90)
                || !inRange(swLng, -180, 180) || !inRange(neLng, -180, 180)) {
            throw new InvalidRequestException("지도 범위의 좌표가 올바르지 않아요.");
        }
        if (swLat >= neLat || swLng >= neLng) {
            throw new InvalidRequestException("지도 범위의 남서쪽 좌표가 북동쪽보다 작아야 해요.");
        }
        if (neLat - swLat > MAX_SPAN_DEGREES || neLng - swLng > MAX_SPAN_DEGREES) {
            throw new InvalidRequestException("지도 범위가 너무 넓어요.");
        }
    }

    public double latSpan() {
        return neLat - swLat;
    }

    public double lngSpan() {
        return neLng - swLng;
    }

    private static boolean inRange(double value, double min, double max) {
        return !Double.isNaN(value) && value >= min && value <= max;
    }
}
