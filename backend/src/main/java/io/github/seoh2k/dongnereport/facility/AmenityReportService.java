package io.github.seoh2k.dongnereport.facility;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.seoh2k.dongnereport.common.GeoPoint;
import io.github.seoh2k.dongnereport.common.NotFoundException;

@Service
public class AmenityReportService {

    /** 버스정류장과 같은 "500m 안" */
    static final int COUNT_RADIUS_M = 500;
    /** 가장 가까운 곳은 1km 안에서 찾는다. 그보다 멀면 "1km 안에 없음"으로 보여준다 */
    static final int NEAREST_RADIUS_M = 1000;

    /**
     * 따로 세는 진료과(결정 012). 상가정보는 내과와 소아과를 한 코드(Q10201)로 묶어 둬서 나눌 수 없다.
     * 치과는 치과의원과 치과병원을 함께 센다.
     */
    static final Map<String, Set<String>> SPECIALTIES = new LinkedHashMap<>();

    static {
        SPECIALTIES.put("INTERNAL_PEDIATRIC", Set.of("Q10201"));
        SPECIALTIES.put("ENT", Set.of("Q10206"));
        SPECIALTIES.put("DENTAL", Set.of("Q10210", "Q10103"));
    }

    private final AmenityReportRepository repository;

    public AmenityReportService(AmenityReportRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public AmenityReport get(long groupId) {
        if (!repository.groupExists(groupId)) {
            throw new NotFoundException("단지를 찾을 수 없어요.");
        }
        Map<AmenitySource, LocalDate> baseDates = repository.findBaseDates();
        LocalDate storeBaseDate = baseDates.get(AmenitySource.STORE);
        LocalDate parkBaseDate = baseDates.get(AmenitySource.PARK);

        Optional<GeoPoint> origin = repository.findGroupLocation(groupId);
        if (origin.isEmpty()) {
            return new AmenityReport(false, AmenityReport.Category.empty(), AmenityReport.Category.empty(),
                    AmenityReport.Category.empty(), AmenityReport.Category.empty(), storeBaseDate, parkBaseDate);
        }
        List<AmenityReportRepository.CountRow> counts = repository.countWithin(origin.get(), COUNT_RADIUS_M);
        Map<AmenityKind, AmenityReport.Place> nearest = repository.findNearest(origin.get(), NEAREST_RADIUS_M);

        return new AmenityReport(true,
                new AmenityReport.Category(count(counts, AmenityKind.CLINIC), nearest.get(AmenityKind.CLINIC),
                        specialties(counts)),
                category(counts, nearest, AmenityKind.PHARMACY),
                category(counts, nearest, AmenityKind.CONVENIENCE),
                category(counts, nearest, AmenityKind.PARK),
                storeBaseDate, parkBaseDate);
    }

    private static AmenityReport.Category category(List<AmenityReportRepository.CountRow> counts,
                                                   Map<AmenityKind, AmenityReport.Place> nearest, AmenityKind kind) {
        return new AmenityReport.Category(count(counts, kind), nearest.get(kind), List.of());
    }

    private static int count(List<AmenityReportRepository.CountRow> counts, AmenityKind kind) {
        return counts.stream().filter(row -> row.kind() == kind).mapToInt(AmenityReportRepository.CountRow::count)
                .sum();
    }

    /** 진료과별 개수. 0곳인 과도 내보내 화면이 "0곳"을 보여줄 수 있게 한다 */
    static List<AmenityReport.Specialty> specialties(List<AmenityReportRepository.CountRow> counts) {
        List<AmenityReport.Specialty> result = new ArrayList<>();
        SPECIALTIES.forEach((key, codes) -> result.add(new AmenityReport.Specialty(key, counts.stream()
                .filter(row -> row.kind() == AmenityKind.CLINIC && codes.contains(row.detail()))
                .mapToInt(AmenityReportRepository.CountRow::count)
                .sum())));
        return result;
    }
}
