package io.github.seoh2k.dongnereport.facility;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

/** 공공데이터포털 미리보기(2026-11-26)의 열 이름을 쓴 예. 학교 이름 일부는 실제 학교가 아니다. */
class SchoolCsvReaderTest {

    private static final String HEADER = "학교ID,학교명,학교급구분,설립일자,설립형태,본교분교구분,운영상태,소재지지번주소,"
            + "소재지도로명주소,시도교육청코드,시도교육청명,교육지원청코드,교육지원청명,생성일자,변경일자,위도,경도,데이터기준일자";

    private final SchoolCsvReader reader = new SchoolCsvReader();

    private static String row(String id, String name, String level, String branch, String status,
                              String road, String lat, String lng) {
        return String.join(",", id, name, level, "1990-03-01", "공립", branch, status, "경기도 군포시 산본동 1",
                road, "7530000", "경기도교육청", "7591000", "경기도군포의왕교육지원청", "2013-11-29", "2025-10-25",
                lat, lng, "2026-03-20");
    }

    @Test
    void readsOperatingElementaryMiddleHighIncludingBranches() {
        String csv = String.join("\n", HEADER,
                row("B1", "산본초등학교", "초등학교", "본교", "운영", "경기도 군포시 산본로 1", "37.36", "126.93"),
                row("B2", "산본중학교", "중학교", "본교", "운영", "경기도 군포시 산본로 2", "37.37", "126.94"),
                row("B3", "산본고등학교", "고등학교", "분교", "운영", "경기도 군포시 산본로 3", "37.38", "126.95"),
                row("B4", "폐교초등학교", "초등학교", "본교", "폐(원)교", "", "37.36", "126.93"),
                row("B5", "군포특수학교", "특수학교", "본교", "운영", "", "37.36", "126.93"));

        SchoolCsvReader.Result result = reader.read(csv.getBytes(StandardCharsets.UTF_8));

        assertThat(result.schools()).extracting(SchoolRecord::schoolId).containsExactly("B1", "B2", "B3");
        assertThat(result.otherLevelOrClosed()).isEqualTo(2);
        SchoolRecord high = result.schools().get(2);
        assertThat(high.level()).isEqualTo(SchoolLevel.HIGH);
        assertThat(high.branch()).isTrue();
        assertThat(high.location().lat()).isEqualTo(37.38);
        assertThat(high.location().lng()).isEqualTo(126.95);
        assertThat(high.baseDate()).isEqualTo(LocalDate.of(2026, 3, 20));
    }

    @Test
    void readsMs949File() {
        String csv = String.join("\r\n", HEADER,
                row("B1", "산본초등학교", "초등학교", "본교", "운영", "경기도 군포시 산본로 1", "37.36", "126.93"));

        SchoolCsvReader.Result result = reader.read(csv.getBytes(Charset.forName("MS949")));

        assertThat(result.schools()).extracting(SchoolRecord::name).containsExactly("산본초등학교");
    }

    @Test
    void readsUtf8FileWithBom() {
        byte[] body = (HEADER + "\n"
                + row("B1", "산본초등학교", "초등학교", "본교", "운영", "", "37.36", "126.93"))
                .getBytes(StandardCharsets.UTF_8);
        byte[] withBom = new byte[body.length + 3];
        withBom[0] = (byte) 0xEF;
        withBom[1] = (byte) 0xBB;
        withBom[2] = (byte) 0xBF;
        System.arraycopy(body, 0, withBom, 3, body.length);

        SchoolCsvReader.Result result = reader.read(withBom);

        assertThat(result.schools()).hasSize(1);
        assertThat(result.schools().get(0).roadAddress()).isNull();
    }

    @Test
    void quotedFieldMayContainComma() {
        String csv = String.join("\n", HEADER,
                row("B1", "\"산본초등학교, 분관\"", "초등학교", "본교", "운영", "\"군포로 1, 2층\"", "37.36", "126.93"));

        SchoolRecord school = reader.read(csv.getBytes(StandardCharsets.UTF_8)).schools().get(0);

        assertThat(school.name()).isEqualTo("산본초등학교, 분관");
        assertThat(school.roadAddress()).isEqualTo("군포로 1, 2층");
    }

    @Test
    void skipsRowsWithInvalidCoordinates() {
        String csv = String.join("\n", HEADER,
                row("B1", "좌표없음초등학교", "초등학교", "본교", "운영", "", "", ""),
                row("B2", "범위밖초등학교", "초등학교", "본교", "운영", "", "0", "0"));

        SchoolCsvReader.Result result = reader.read(csv.getBytes(StandardCharsets.UTF_8));

        assertThat(result.schools()).isEmpty();
        assertThat(result.invalid()).isEqualTo(2);
    }

    @Test
    void missingRequiredColumnIsAnError() {
        String csv = "학교ID,학교명\nB1,산본초등학교";

        assertThatThrownBy(() -> reader.read(csv.getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("위도");
    }
}
