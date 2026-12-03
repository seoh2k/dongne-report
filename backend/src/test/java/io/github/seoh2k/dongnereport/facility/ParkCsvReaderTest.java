package io.github.seoh2k.dongnereport.facility;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class ParkCsvReaderTest {

    private final ParkCsvReader reader = new ParkCsvReader();

    @Test
    void readsParksAndSkipsCemeteryParks() {
        String csv = """
                관리번호,공원명,공원구분,소재지도로명주소,위도,경도,공원면적,데이터기준일자
                41410-00001,산본중앙공원,근린공원,경기도 군포시 산본로 1,37.36,126.93,"12,500.5",2026-03-13
                41410-00002,수리어린이공원,어린이공원,,37.36,126.93,0,2026-03-13
                41410-00003,군포묘지공원,묘지공원,,37.36,126.93,90000,2026-03-13
                41410-00004,좌표없는공원,소공원,,,,100,2026-03-13
                """;

        ParkCsvReader.Result result = reader.read(csv.getBytes(StandardCharsets.UTF_8));

        assertThat(result.parks()).extracting(AmenityRecord::name).containsExactly("산본중앙공원", "수리어린이공원");
        AmenityRecord first = result.parks().get(0);
        assertThat(first.kind()).isEqualTo(AmenityKind.PARK);
        assertThat(first.detail()).isEqualTo("근린공원");
        assertThat(first.areaM2()).isEqualTo(12500.5);
        assertThat(first.baseDate()).isEqualTo(LocalDate.of(2026, 3, 13));
        assertThat(result.parks().get(1).areaM2()).isNull();
        assertThat(result.excluded()).isEqualTo(1);
        assertThat(result.invalid()).isEqualTo(1);
    }
}
