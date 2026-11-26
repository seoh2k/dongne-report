package io.github.seoh2k.dongnereport.facility;

import java.time.LocalDate;

import io.github.seoh2k.dongnereport.common.GeoPoint;

/** 역 파일의 한 줄(역 하나와 노선 하나) 중 적재할 값 */
public record StationRecord(
        String stationCode,
        String name,
        String lineName,
        GeoPoint location,
        LocalDate baseDate) {
}
