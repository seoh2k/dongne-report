package io.github.seoh2k.dongnereport.facility;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

/**
 * 실제 역 파일의 머리글은 확인하지 못했다. 공공데이터포털 설명의 항목 이름으로 만든 예다.
 * 열 이름이 다르면 StationCsvReader의 후보 목록에 추가한다.
 */
class StationCsvReaderTest {

    private final StationCsvReader reader = new StationCsvReader();

    @Test
    void readsOneRowPerStationAndLine() {
        String csv = String.join("\n",
                "역번호,역사명,노선번호,노선명,영문역사명,환승역구분,역위도,역경도,운영기관명,데이터기준일자",
                "P149,금정,S1101,1호선,Geumjeong,환승역,37.3723,126.9431,한국철도공사,2024-12-31",
                "443,금정,S1104,4호선,Geumjeong,환승역,37.3720,126.9433,한국철도공사,2024-12-31",
                ",,,,,,,,,");

        StationCsvReader.Result result = reader.read(csv.getBytes(StandardCharsets.UTF_8));

        assertThat(result.stations()).hasSize(2);
        StationRecord first = result.stations().get(0);
        assertThat(first.name()).isEqualTo("금정역");
        assertThat(first.lineName()).isEqualTo("1호선");
        assertThat(first.stationCode()).isEqualTo("P149");
        assertThat(first.location().lat()).isEqualTo(37.3723);
        assertThat(first.baseDate()).isEqualTo(LocalDate.of(2024, 12, 31));
    }

    @Test
    void acceptsPlainLatLngHeadersAndMs949() {
        String csv = "역사명,노선명,위도,경도\n산본역,4호선,37.358,126.933";

        StationCsvReader.Result result = reader.read(csv.getBytes(Charset.forName("MS949")));

        assertThat(result.stations()).extracting(StationRecord::name).containsExactly("산본역");
        assertThat(result.stations().get(0).stationCode()).isNull();
        assertThat(result.stations().get(0).baseDate()).isNull();
    }

    @Test
    void skipsRowsWithoutCoordinates() {
        String csv = "역사명,노선명,위도,경도\n산본역,4호선,,\n,4호선,37.3,126.9";

        StationCsvReader.Result result = reader.read(csv.getBytes(StandardCharsets.UTF_8));

        assertThat(result.stations()).isEmpty();
        assertThat(result.invalid()).isEqualTo(2);
    }

    @Test
    void unknownHeaderShowsActualColumns() {
        assertThatThrownBy(() -> reader.read("STATION,LINE\nA,B".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("STATION");
    }
}
