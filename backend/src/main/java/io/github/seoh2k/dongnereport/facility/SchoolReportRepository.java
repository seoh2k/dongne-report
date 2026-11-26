package io.github.seoh2k.dongnereport.facility;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import io.github.seoh2k.dongnereport.common.GeoPoint;

public interface SchoolReportRepository {

    boolean groupExists(long groupId);

    /** 묶음에서 해제되지 않은 거래가 가장 많은 건물의 좌표(결정 006). 아직 변환하지 못했으면 빈 값 */
    Optional<GeoPoint> findGroupLocation(long groupId);

    /** origin에서 radiusM 안의 학교를 학교급마다 가까운 순서로 perLevel곳까지 */
    List<Row> findNearby(GeoPoint origin, int radiusM, int perLevel);

    /** 적재한 학교 파일의 기준일. 학교가 하나도 없으면 빈 값 */
    Optional<LocalDate> findBaseDate();

    record Row(SchoolLevel level, String name, int distanceM, double lat, double lng) {
    }
}
