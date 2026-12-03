package io.github.seoh2k.dongnereport.complex;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.seoh2k.dongnereport.ingest.TradeIngestProperties;

class RegionNamesTest {

    @Test
    void seoulGuKeepsGuName() {
        assertThat(RegionNames.of("11680")).contains("서울특별시 강남구");
    }

    @Test
    void gyeonggiGeneralGuUsesCityNameOnly() {
        assertThat(RegionNames.of("41117")).contains("경기도 수원시");
        assertThat(RegionNames.of("41465")).contains("경기도 용인시");
        assertThat(RegionNames.of("41410")).contains("경기도 군포시");
    }

    @Test
    void incheonUnchangedGuKeepsGuName() {
        assertThat(RegionNames.of("28177")).contains("인천광역시 미추홀구");
        assertThat(RegionNames.of("28710")).contains("인천광역시 강화군");
    }

    @Test
    void incheonReorganizedGuUsesCityNameOnly() {
        assertThat(RegionNames.of("28110")).contains("인천광역시");
        assertThat(RegionNames.of("28260")).contains("인천광역시");
    }

    @Test
    void coversAllSeoulGu() {
        assertThat(RegionNames.codes().stream().filter(code -> code.startsWith("11"))).hasSize(25);
    }

    @Test
    void unknownRegionCodeStopsStartup() {
        assertThatThrownBy(() -> new TradeIngestProperties(List.of("41410", "99999"), 3, 36, Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("99999");
    }

    @Test
    void shortNameDropsProvince() {
        assertThat(RegionNames.shortName("11710")).contains("송파구");
        assertThat(RegionNames.shortName("41117")).contains("수원시");
        assertThat(RegionNames.shortName("99999")).isEmpty();
    }
}
