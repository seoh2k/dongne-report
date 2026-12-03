package io.github.seoh2k.dongnereport.coverage;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import io.github.seoh2k.dongnereport.complex.RegionNames;
import io.github.seoh2k.dongnereport.complex.RegionNames.Region;
import io.github.seoh2k.dongnereport.complex.RegionNames.Sido;

/**
 * 수집한 시군구 코드로 지원 지역 안내를 만든다(결정 010). DB를 모르는 순수 계산이라 따로 시험한다.
 *
 * <ul>
 *   <li>시도의 지역을 모두 모았으면 시도 이름으로 줄인다. 예: "서울"</li>
 *   <li>서울, 경기, 인천을 모두 모았으면 "수도권"이다.</li>
 *   <li>일부만 모았으면 지역 이름을 쓴다. 예: "군포시". 같은 시의 여러 코드는 한 번만 센다.</li>
 *   <li>이름이 넷 이상이면 셋까지 쓰고 "외 N곳"을 붙인다.</li>
 * </ul>
 */
final class CoverageLabel {

    static final int MAX_NAMES = 3;

    private CoverageLabel() {
    }

    static Coverage of(Collection<String> coveredCodes) {
        Set<String> covered = Set.copyOf(coveredCodes);
        // RegionNames의 순서(서울, 경기, 인천, 그 안에서는 코드 순)를 따른다.
        List<Region> regions = RegionNames.codes().stream()
                .filter(covered::contains)
                .map(code -> RegionNames.region(code).orElseThrow())
                .toList();
        if (regions.isEmpty()) {
            return new Coverage(null, List.of());
        }

        List<String> names = new ArrayList<>();
        Set<Sido> fullSidos = EnumSet.noneOf(Sido.class);
        for (Sido sido : Sido.values()) {
            Set<String> labels = new LinkedHashSet<>();
            regions.stream().filter(region -> region.sido() == sido).map(Region::label).forEach(labels::add);
            if (labels.isEmpty()) {
                continue;
            }
            if (labels.containsAll(RegionNames.labels(sido))) {
                fullSidos.add(sido);
                names.add(sido.shortName());
            } else {
                names.addAll(labels);
            }
        }

        List<String> addresses = regions.stream().map(Region::addressPrefix).distinct().toList();
        if (fullSidos.size() == Sido.values().length) {
            return new Coverage("수도권", addresses);
        }
        return new Coverage(shorten(names), addresses);
    }

    private static String shorten(List<String> names) {
        if (names.size() <= MAX_NAMES) {
            return String.join(", ", names);
        }
        return String.join(", ", names.subList(0, MAX_NAMES)) + " 외 " + (names.size() - MAX_NAMES) + "곳";
    }
}
