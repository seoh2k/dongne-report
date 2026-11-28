package io.github.seoh2k.dongnereport.facility;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import io.github.seoh2k.dongnereport.common.GeoPoint;

public interface TransitReportRepository {

    boolean groupExists(long groupId);

    /** 묶음에서 해제되지 않은 거래가 가장 많은 건물의 좌표(결정 006). 아직 변환하지 못했으면 빈 값 */
    Optional<GeoPoint> findGroupLocation(long groupId);

    /** origin에서 radiusM 안의 역-노선 줄을 가까운 순서로 limit줄까지 */
    List<StationRow> findStations(GeoPoint origin, int radiusM, int limit);

    /** origin에서 radiusM 안이고 since 이후에 받은 정류장 전체, 가까운 순서 */
    List<TransitReport.Stop> findBusStops(GeoPoint origin, int radiusM, Instant since);

    Optional<LocalDate> findStationBaseDate();

    /** since 이후에 받은 정류장 중 가장 최근에 받은 날(한국 시간) */
    Optional<LocalDate> findBusBaseDate(Instant since);

    /** 단지 주변 정류장의 기준일. 서울 파일 정류장은 파일 기준일이다(결정 009) */
    Optional<LocalDate> findBusBaseDateNear(GeoPoint origin, int radiusM, Instant since);

    record StationRow(String name, String lineName, int distanceM, double lat, double lng) {
    }
}
