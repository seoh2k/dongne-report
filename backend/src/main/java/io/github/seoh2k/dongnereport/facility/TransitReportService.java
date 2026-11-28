package io.github.seoh2k.dongnereport.facility;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.seoh2k.dongnereport.common.GeoPoint;
import io.github.seoh2k.dongnereport.common.NotFoundException;

@Service
public class TransitReportService {

    /** 결정 007: 2km 안에서 가까운 역 두 곳까지 */
    static final int STATION_RADIUS_M = 2000;
    static final int STATION_COUNT = 2;
    /** 역 두 곳을 묶어 내려면 노선별 줄을 넉넉히 읽는다. 한 역에 노선이 다섯 개여도 충분하다. */
    static final int STATION_ROW_LIMIT = 20;
    /** TAGO 조회 반경과 같다. 화면 설계의 "500m 안" */
    static final int BUS_RADIUS_M = 500;
    /** 결정 007: 이 기간 동안 다시 보이지 않은 정류장은 없어진 것으로 보고 뺀다. 매달 수집이 한 번 실패해도 남는다 */
    static final Duration BUS_STALE_AFTER = Duration.ofDays(60);

    private final TransitReportRepository repository;
    private final Clock clock;

    @Autowired
    public TransitReportService(TransitReportRepository repository) {
        this(repository, Clock.systemUTC());
    }

    TransitReportService(TransitReportRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public TransitReport get(long groupId) {
        if (!repository.groupExists(groupId)) {
            throw new NotFoundException("단지를 찾을 수 없어요.");
        }
        Instant since = clock.instant().minus(BUS_STALE_AFTER);
        LocalDate stationBaseDate = repository.findStationBaseDate().orElse(null);
        LocalDate busBaseDate = repository.findBusBaseDate(since).orElse(null);

        Optional<GeoPoint> origin = repository.findGroupLocation(groupId);
        if (origin.isEmpty()) {
            return new TransitReport(false, List.of(), TransitReport.Bus.empty(), stationBaseDate, busBaseDate);
        }
        List<TransitReport.Station> stations = groupByStation(
                repository.findStations(origin.get(), STATION_RADIUS_M, STATION_ROW_LIMIT));
        List<TransitReport.Stop> stops = repository.findBusStops(origin.get(), BUS_RADIUS_M, since);
        // 서울 정류장은 파일 기준일이라 TAGO 수집일과 다르다. 주변 정류장의 기준일을 먼저 쓰고, 없으면 전체 수집일을 쓴다.
        busBaseDate = repository.findBusBaseDateNear(origin.get(), BUS_RADIUS_M, since).orElse(busBaseDate);
        TransitReport.Bus bus = new TransitReport.Bus(stops.size(),
                stops.isEmpty() ? null : stops.get(0).distanceM(), stops);
        return new TransitReport(true, stations, bus, stationBaseDate, busBaseDate);
    }

    /**
     * 가까운 순서의 역-노선 줄을 역 이름으로 묶는다. 거리와 좌표는 그 역에서 가장 가까운 줄의 값이다.
     * 예: 금정역 1호선(800m), 금정역 4호선(820m) → 금정역 [1호선, 4호선] 800m
     */
    static List<TransitReport.Station> groupByStation(List<TransitReportRepository.StationRow> rows) {
        Map<String, List<TransitReportRepository.StationRow>> byName = new LinkedHashMap<>();
        for (TransitReportRepository.StationRow row : rows) {
            byName.computeIfAbsent(row.name(), name -> new ArrayList<>()).add(row);
        }
        return byName.values().stream()
                .limit(STATION_COUNT)
                .map(group -> {
                    TransitReportRepository.StationRow nearest = group.get(0);
                    List<String> lines = group.stream().map(TransitReportRepository.StationRow::lineName)
                            .distinct().toList();
                    return new TransitReport.Station(nearest.name(), lines, nearest.distanceM(),
                            nearest.lat(), nearest.lng());
                })
                .toList();
    }
}
