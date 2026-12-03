package io.github.seoh2k.dongnereport.facility;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.StringReader;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class StoreCsvReaderTest {

    private static final String HEADER = "﻿\"상가업소번호\",\"상호명\",\"지점명\",\"상권업종대분류명\",\"상권업종소분류코드\","
            + "\"상권업종소분류명\",\"경도\",\"위도\"\n";
    private static final LocalDate BASE = LocalDate.of(2026, 9, 30);

    private final StoreCsvReader reader = new StoreCsvReader();

    @Test
    void keepsOnlyClinicsPharmaciesAndConvenienceStores() throws IOException {
        String csv = HEADER
                + "\"A1\",\"GS25\",\"산본점\",\"소매\",\"G20405\",\"편의점\",126.93,37.36\n"
                + "\"A2\",\"온누리약국\",\"\",\"소매\",\"G21501\",\"약국\",126.93,37.36\n"
                + "\"A3\",\"튼튼내과의원\",\"\",\"보건의료\",\"Q10201\",\"내과/소아과 의원\",126.93,37.36\n"
                + "\"A4\",\"행복요양병원\",\"\",\"보건의료\",\"Q10105\",\"요양병원\",126.93,37.36\n"
                + "\"A5\",\"분식집\",\"\",\"음식\",\"I21201\",\"김밥/만두/분식\",126.93,37.36\n"
                + "\"A6\",\"좌표없는약국\",\"\",\"소매\",\"G21501\",\"약국\",,\n";

        StoreCsvReader.Result result = reader.read(new StringReader(csv), BASE);

        assertThat(result.records()).extracting(AmenityRecord::sourceId).containsExactly("A1", "A2", "A3");
        assertThat(result.records()).extracting(AmenityRecord::kind)
                .containsExactly(AmenityKind.CONVENIENCE, AmenityKind.PHARMACY, AmenityKind.CLINIC);
        assertThat(result.records().get(0).name()).isEqualTo("GS25 산본점");
        assertThat(result.records().get(2).detail()).isEqualTo("Q10201");
        assertThat(result.records().get(0).baseDate()).isEqualTo(BASE);
        assertThat(result.otherIndustry()).isEqualTo(2);
        assertThat(result.invalid()).isEqualTo(1);
    }

    @Test
    void branchAlreadyInNameIsNotRepeated() throws IOException {
        String csv = HEADER + "\"A1\",\"CU 산본점\",\"산본점\",\"소매\",\"G20405\",\"편의점\",126.93,37.36\n";

        assertThat(reader.read(new StringReader(csv), BASE).records().get(0).name()).isEqualTo("CU 산본점");
    }

    @Test
    void missingColumnStops() {
        assertThatThrownBy(() -> reader.read(new StringReader("\"상호명\",\"경도\"\n\"가\",1\n"), BASE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("상가업소번호");
    }

    @Test
    void baseDateFromFileNameIsLastDayOfMonth() {
        assertThat(StoreCsvReader.baseDateFromFileName("소상공인시장진흥공단_상가(상권)정보_경기_202609.csv"))
                .contains(LocalDate.of(2026, 9, 30));
        assertThat(StoreCsvReader.baseDateFromFileName("상가.csv")).isEmpty();
    }

    @Test
    void storeCodeClassification() {
        assertThat(AmenityKind.fromStoreCode("Q10102")).contains(AmenityKind.CLINIC);   // 일반병원
        assertThat(AmenityKind.fromStoreCode("Q10211")).contains(AmenityKind.CLINIC);   // 한의원
        assertThat(AmenityKind.fromStoreCode("Q10212")).isEmpty();                      // 방사선 진단/병리 검사 의원
        assertThat(AmenityKind.fromStoreCode("M11101")).isEmpty();                      // 동물병원
        assertThat(AmenityKind.fromStoreCode(null)).isEmpty();
    }
}
