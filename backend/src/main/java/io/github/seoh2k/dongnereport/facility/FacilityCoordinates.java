package io.github.seoh2k.dongnereport.facility;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Optional;

import io.github.seoh2k.dongnereport.common.GeoPoint;

/** 시설 파일과 응답의 위도, 경도, 기준일 문자열을 읽는다. */
final class FacilityCoordinates {

    private FacilityCoordinates() {
    }

    /** 숫자가 아니거나 국내 범위 밖이면 빈 값 */
    static Optional<GeoPoint> parse(String lat, String lng) {
        try {
            GeoPoint point = new GeoPoint(Double.parseDouble(lat.trim()), Double.parseDouble(lng.trim()));
            return point.withinKorea() ? Optional.of(point) : Optional.empty();
        } catch (NullPointerException | NumberFormatException e) {
            return Optional.empty();
        }
    }

    /** "2026-03-20" 형식. 비었거나 형식이 다르면 null */
    static LocalDate parseDate(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
