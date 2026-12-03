package io.github.seoh2k.dongnereport.coverage;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.seoh2k.dongnereport.complex.RegionNames;
import io.github.seoh2k.dongnereport.complex.RegionNames.Sido;

class CoverageLabelTest {

    @Test
    void nothingCollectedHasNoLabel() {
        assertThat(CoverageLabel.of(List.of())).isEqualTo(new Coverage(null, List.of()));
    }

    @Test
    void singleCityUsesItsName() {
        assertThat(CoverageLabel.of(List.of("41410")))
                .isEqualTo(new Coverage("군포시", List.of("경기도 군포시")));
    }

    @Test
    void cityWithSeveralGuCodesCountsOnce() {
        Coverage coverage = CoverageLabel.of(List.of("41111", "41113", "41410"));

        assertThat(coverage.label()).isEqualTo("수원시, 군포시");
        assertThat(coverage.regions()).containsExactly("경기도 수원시", "경기도 군포시");
    }

    @Test
    void moreThanThreeNamesAreShortened() {
        Coverage coverage = CoverageLabel.of(List.of("41410", "41430", "41171", "41290", "41210"));

        assertThat(coverage.label()).isEqualTo("안양시, 광명시, 과천시 외 2곳");
    }

    @Test
    void wholeSidoUsesSidoNameAndKeepsOtherPartialNames() {
        List<String> codes = new ArrayList<>(codesOf(Sido.SEOUL));
        codes.add("41410");

        assertThat(CoverageLabel.of(codes).label()).isEqualTo("서울, 군포시");
    }

    @Test
    void seoulAndGyeonggiWithoutIncheon() {
        // 지금 수집 대상(부천 41190, 화성 41590 옛 코드를 뺀 72곳)과 같은 모양이다.
        List<String> codes = new ArrayList<>(codesOf(Sido.SEOUL));
        codes.addAll(codesOf(Sido.GYEONGGI).stream().filter(c -> !c.equals("41190") && !c.equals("41590")).toList());

        assertThat(CoverageLabel.of(codes).label()).isEqualTo("서울, 경기");
    }

    @Test
    void allThreeSidosAreCapitalArea() {
        Coverage coverage = CoverageLabel.of(RegionNames.codes());

        assertThat(coverage.label()).isEqualTo("수도권");
        assertThat(coverage.regions()).contains("서울특별시 강남구", "경기도 군포시", "인천광역시");
    }

    private static List<String> codesOf(Sido sido) {
        return RegionNames.codes().stream()
                .filter(code -> RegionNames.region(code).orElseThrow().sido() == sido)
                .toList();
    }
}
