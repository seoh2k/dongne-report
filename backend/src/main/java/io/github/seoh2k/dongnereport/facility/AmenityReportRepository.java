package io.github.seoh2k.dongnereport.facility;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import io.github.seoh2k.dongnereport.common.GeoPoint;

public interface AmenityReportRepository {

    boolean groupExists(long groupId);

    Optional<GeoPoint> findGroupLocation(long groupId);

    /** 반경 안 개수를 종류와 detail(업종 코드, 공원구분)별로 센다 */
    List<CountRow> countWithin(GeoPoint origin, int radiusM);

    /** 종류마다 반경 안에서 가장 가까운 한 곳 */
    Map<AmenityKind, AmenityReport.Place> findNearest(GeoPoint origin, int radiusM);

    Map<AmenitySource, LocalDate> findBaseDates();

    record CountRow(AmenityKind kind, String detail, int count) {
    }
}
