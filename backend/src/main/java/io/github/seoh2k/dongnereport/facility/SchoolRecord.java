package io.github.seoh2k.dongnereport.facility;

import java.time.LocalDate;

import io.github.seoh2k.dongnereport.common.GeoPoint;

/** 학교 파일의 한 줄 중 적재할 값 */
public record SchoolRecord(
        String schoolId,
        String name,
        SchoolLevel level,
        boolean branch,
        String roadAddress,
        GeoPoint location,
        LocalDate baseDate) {
}
