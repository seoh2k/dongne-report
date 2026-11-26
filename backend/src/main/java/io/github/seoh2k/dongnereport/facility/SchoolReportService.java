package io.github.seoh2k.dongnereport.facility;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.seoh2k.dongnereport.common.GeoPoint;
import io.github.seoh2k.dongnereport.common.NotFoundException;

@Service
public class SchoolReportService {

    /** 화면 설계: 2km 안에서 찾는다. */
    static final int RADIUS_M = 2000;
    /** 화면 설계: 학교급마다 가까운 순서로 두 곳까지 */
    static final int PER_LEVEL = 2;

    private final SchoolReportRepository repository;

    public SchoolReportService(SchoolReportRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public SchoolReport get(long groupId) {
        if (!repository.groupExists(groupId)) {
            throw new NotFoundException("단지를 찾을 수 없어요.");
        }
        LocalDate baseDate = repository.findBaseDate().orElse(null);
        Optional<GeoPoint> origin = repository.findGroupLocation(groupId);
        if (origin.isEmpty()) {
            return new SchoolReport(false, List.of(), List.of(), List.of(), baseDate);
        }
        List<SchoolReportRepository.Row> rows = repository.findNearby(origin.get(), RADIUS_M, PER_LEVEL);
        return new SchoolReport(true, of(rows, SchoolLevel.ELEMENTARY), of(rows, SchoolLevel.MIDDLE),
                of(rows, SchoolLevel.HIGH), baseDate);
    }

    private static List<SchoolReport.NearbySchool> of(List<SchoolReportRepository.Row> rows, SchoolLevel level) {
        return rows.stream()
                .filter(row -> row.level() == level)
                .map(row -> new SchoolReport.NearbySchool(row.name(), row.distanceM(), row.lat(), row.lng()))
                .toList();
    }
}
