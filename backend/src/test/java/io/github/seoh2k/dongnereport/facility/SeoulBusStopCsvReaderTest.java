package io.github.seoh2k.dongnereport.facility;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class SeoulBusStopCsvReaderTest {

    private final SeoulBusStopCsvReader reader = new SeoulBusStopCsvReader();

    @Test
    void readsStopsWithCoordinates() {
        String csv = """
                NODE_ID,ARS_ID,정류소명,X좌표,Y좌표,정류소타입
                100000001,01001,종로2가사거리,126.987752,37.569808,중앙차로
                100000002,01002,창경궁.서울대학교병원,126.996566,37.579183,일반차로
                """;

        SeoulBusStopCsvReader.Result result = reader.read(csv.getBytes(StandardCharsets.UTF_8));

        assertThat(result.stops()).extracting(SeoulBusStopCsvReader.SeoulBusStop::name)
                .containsExactly("종로2가사거리", "창경궁.서울대학교병원");
        assertThat(result.stops().get(0).location().lat()).isEqualTo(37.569808);
        assertThat(result.stops().get(0).location().lng()).isEqualTo(126.987752);
        assertThat(result.invalid()).isZero();
    }

    @Test
    void skipsRowsWithMissingValues() {
        String csv = """
                정류소ID,정류소명,X좌표,Y좌표
                1,종로2가사거리,126.987752,37.569808
                2,,126.99,37.57
                3,좌표없음,,
                """;

        SeoulBusStopCsvReader.Result result = reader.read(csv.getBytes(StandardCharsets.UTF_8));

        assertThat(result.stops()).hasSize(1);
        assertThat(result.invalid()).isEqualTo(2);
    }

    @Test
    void stopsWhenCoordinatesAreNotLatitudeLongitude() {
        // EPSG:5179 같은 미터 단위 좌표면 서울 범위를 크게 벗어난다.
        String csv = """
                정류소ID,정류소명,X좌표,Y좌표
                1,종로2가사거리,953898.1,1952105.3
                2,광화문,953100.7,1953200.2
                """;

        assertThatThrownBy(() -> reader.read(csv.getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("좌표계");
    }

    @Test
    void unknownHeadersAreReported() {
        String csv = "아이디,이름,경도값,위도값\n1,a,126.98,37.56\n";

        assertThatThrownBy(() -> reader.read(csv.getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("아이디");
    }
}
