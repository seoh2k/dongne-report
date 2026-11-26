package io.github.seoh2k.dongnereport.facility;

import java.time.LocalDate;
import java.util.List;

/**
 * 리포트의 교통 항목. 거리는 단지 대표 좌표(결정 006)에서 잰 직선거리(미터, 반올림)다.
 *
 * @param located         단지 좌표가 있는지. false면 거리를 잴 수 없어 목록이 모두 비어 있다
 * @param stations        2km 안에서 가까운 역 두 곳까지. 같은 역의 여러 노선은 한 곳으로 묶는다(결정 007)
 * @param stationBaseDate 역 파일의 데이터기준일자. 역 파일을 아직 적재하지 않았으면 null
 * @param busBaseDate     버스정류장을 마지막으로 받은 날(한국 시간). 아직 받지 않았으면 null
 */
public record TransitReport(
        boolean located,
        List<Station> stations,
        Bus bus,
        LocalDate stationBaseDate,
        LocalDate busBaseDate) {

    public record Station(String name, List<String> lines, int distanceM, double lat, double lng) {
    }

    /**
     * @param countWithin500m  반경 500m 안 정류장 수
     * @param nearestDistanceM 가장 가까운 정류장까지 거리. 없으면 null
     * @param stops            반경 500m 안 정류장 전체, 가까운 순서. 지도 화면이 쓴다
     */
    public record Bus(int countWithin500m, Integer nearestDistanceM, List<Stop> stops) {

        static Bus empty() {
            return new Bus(0, null, List.of());
        }
    }

    public record Stop(String name, int distanceM, double lat, double lng) {
    }
}
