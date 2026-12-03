package io.github.seoh2k.dongnereport.facility;

import java.time.LocalDate;

import io.github.seoh2k.dongnereport.common.GeoPoint;

/**
 * 적재할 생활시설 한 곳.
 *
 * @param sourceId 상가업소번호 또는 공원 관리번호
 * @param detail   상가는 상권업종소분류코드, 공원은 공원구분
 * @param areaM2   공원 면적(제곱미터). 상가는 null
 */
public record AmenityRecord(
        AmenitySource source,
        String sourceId,
        AmenityKind kind,
        String detail,
        String name,
        GeoPoint location,
        Double areaM2,
        LocalDate baseDate) {
}
