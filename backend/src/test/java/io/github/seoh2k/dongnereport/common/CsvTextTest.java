package io.github.seoh2k.dongnereport.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class CsvTextTest {

    @Test
    void parsesEscapedQuotesAndCrLf() {
        assertThat(CsvText.parse("a,\"b\"\"c\"\r\nd,e\r\n"))
                .isEqualTo(List.of(List.of("a", "b\"c"), List.of("d", "e")));
    }

    @Test
    void quotedFieldMayContainCommaAndNewline() {
        assertThat(CsvText.parse("\"a,b\",\"c\nd\"")).isEqualTo(List.of(List.of("a,b", "c\nd")));
    }

    @Test
    void decodesUtf8Ms949AndBom() {
        String text = "역사명,노선명";
        assertThat(CsvText.decode(text.getBytes(StandardCharsets.UTF_8))).isEqualTo(text);
        assertThat(CsvText.decode(text.getBytes(Charset.forName("MS949")))).isEqualTo(text);
        byte[] body = text.getBytes(StandardCharsets.UTF_8);
        byte[] withBom = new byte[body.length + 3];
        withBom[0] = (byte) 0xEF;
        withBom[1] = (byte) 0xBB;
        withBom[2] = (byte) 0xBF;
        System.arraycopy(body, 0, withBom, 3, body.length);
        assertThat(CsvText.decode(withBom)).isEqualTo(text);
    }

    @Test
    void findsColumnsByAnyCandidateName() {
        Map<String, Integer> columns = CsvText.columns(List.of("역번호", "역사명", "역위도"),
                Map.of("name", List.of("역사명", "역명"), "lat", List.of("위도", "역위도")),
                Map.of("code", List.of("역번호"), "date", List.of("데이터기준일자")));

        assertThat(columns).containsEntry("name", 1).containsEntry("lat", 2).containsEntry("code", 0)
                .doesNotContainKey("date");
    }

    @Test
    void missingRequiredColumnShowsActualHeader() {
        assertThatThrownBy(() -> CsvText.columns(List.of("역사명"), Map.of("lat", List.of("위도")), Map.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lat")
                .hasMessageContaining("역사명");
    }

    @Test
    void streamReadsSameAsParseAndDropsBom() throws IOException {
        String text = "\uFEFF이름,값\r\n\"가,나\",\"줄\n바꿈\"\n\"따옴표\"\"\",끝";
        List<List<String>> rows = new ArrayList<>();

        CsvText.stream(new StringReader(text), rows::add);

        assertThat(rows).isEqualTo(List.of(
                List.of("이름", "값"),
                List.of("가,나", "줄\n바꿈"),
                List.of("따옴표\"", "끝")));
    }
}
