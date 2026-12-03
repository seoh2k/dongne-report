package io.github.seoh2k.dongnereport.facility;

import java.io.IOException;
import java.io.Reader;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import io.github.seoh2k.dongnereport.common.CsvText;
import io.github.seoh2k.dongnereport.common.GeoPoint;

/**
 * 소상공인시장진흥공단 상가(상권)정보 CSV를 읽는다(결정 012). 시도별 파일이 수백 MB라 한 줄씩 읽고,
 * 병·의원, 약국, 편의점만 남긴다. 파일은 UTF-8이고 열 이름은 2026-09 파일로 확인했다.
 */
@Component
public class StoreCsvReader {

    static final String COL_ID = "상가업소번호";
    static final String COL_NAME = "상호명";
    static final String COL_BRANCH = "지점명";
    static final String COL_CODE = "상권업종소분류코드";
    static final String COL_LNG = "경도";
    static final String COL_LAT = "위도";
    private static final Map<String, List<String>> REQUIRED = new LinkedHashMap<>();
    /** 파일 이름 끝의 기준 연월. 예: 소상공인시장진흥공단_상가(상권)정보_경기_202609.csv */
    private static final Pattern YEAR_MONTH = Pattern.compile("_(\\d{4})(\\d{2})\\.csv$");

    static {
        for (String name : List.of(COL_ID, COL_NAME, COL_BRANCH, COL_CODE, COL_LNG, COL_LAT)) {
            REQUIRED.put(name, List.of(name));
        }
    }

    /**
     * @param baseDate 자료 기준일. 파일에 기준일 열이 없어 파일 이름이나 설정으로 받는다
     */
    public Result read(Reader reader, LocalDate baseDate) throws IOException {
        var state = new Object() {
            Map<String, Integer> columns;
            final List<AmenityRecord> records = new ArrayList<>();
            int otherIndustry;
            int invalid;
        };
        CsvText.stream(reader, row -> {
            if (state.columns == null) {
                state.columns = CsvText.columns(row, REQUIRED, Map.of());
                return;
            }
            if (CsvText.isBlankRow(row)) {
                return;
            }
            Optional<AmenityKind> kind = AmenityKind.fromStoreCode(CsvText.cell(row, state.columns, COL_CODE));
            if (kind.isEmpty()) {
                state.otherIndustry++;
                return;
            }
            toRecord(row, state.columns, kind.get(), baseDate)
                    .ifPresentOrElse(state.records::add, () -> state.invalid++);
        });
        if (state.columns == null) {
            throw new IllegalArgumentException("상가정보 파일이 비어 있음");
        }
        return new Result(state.records, state.otherIndustry, state.invalid);
    }

    /** 파일 이름의 기준 연월(예: 202609)을 그 달 마지막 날로 바꾼다. 없으면 빈 값 */
    public static Optional<LocalDate> baseDateFromFileName(String fileName) {
        Matcher m = YEAR_MONTH.matcher(fileName);
        if (!m.find()) {
            return Optional.empty();
        }
        int month = Integer.parseInt(m.group(2));
        if (month < 1 || month > 12) {
            return Optional.empty();
        }
        return Optional.of(YearMonth.of(Integer.parseInt(m.group(1)), month).atEndOfMonth());
    }

    private static Optional<AmenityRecord> toRecord(List<String> row, Map<String, Integer> columns, AmenityKind kind,
                                                    LocalDate baseDate) {
        String id = CsvText.cell(row, columns, COL_ID);
        String name = CsvText.cell(row, columns, COL_NAME);
        if (id.isEmpty() || name.isEmpty()) {
            return Optional.empty();
        }
        Optional<GeoPoint> location = FacilityCoordinates.parse(
                CsvText.cell(row, columns, COL_LAT), CsvText.cell(row, columns, COL_LNG));
        if (location.isEmpty()) {
            return Optional.empty();
        }
        String branch = CsvText.cell(row, columns, COL_BRANCH);
        // "GS25" + "산본점"처럼 지점명이 따로 있는 경우가 있다. 상호명에 이미 들어 있으면 붙이지 않는다.
        String fullName = branch.isEmpty() || name.contains(branch) ? name : name + " " + branch;
        return Optional.of(new AmenityRecord(AmenitySource.STORE, id, kind,
                CsvText.cell(row, columns, COL_CODE), truncate(fullName, 200), location.get(), null, baseDate));
    }

    static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }

    /**
     * @param otherIndustry 병·의원, 약국, 편의점이 아니라서 뺀 줄
     * @param invalid       번호, 이름, 좌표가 없거나 잘못되어 뺀 줄
     */
    public record Result(List<AmenityRecord> records, int otherIndustry, int invalid) {
    }
}
