package io.github.seoh2k.dongnereport.facility;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

import io.github.seoh2k.dongnereport.common.CsvText;
import io.github.seoh2k.dongnereport.common.GeoPoint;

/**
 * 전국초중등학교위치표준데이터 CSV를 읽는다.
 * 열 순서가 바뀌어도 되도록 머리글 이름으로 열을 찾는다. 열 이름은 공공데이터포털 미리보기(2026-11-26)로 확인했다.
 */
@Component
public class SchoolCsvReader {

    static final String COL_ID = "학교ID";
    static final String COL_NAME = "학교명";
    static final String COL_LEVEL = "학교급구분";
    static final String COL_BRANCH = "본교분교구분";
    static final String COL_STATUS = "운영상태";
    static final String COL_ROAD = "소재지도로명주소";
    static final String COL_LAT = "위도";
    static final String COL_LNG = "경도";
    static final String COL_BASE_DATE = "데이터기준일자";
    private static final Map<String, List<String>> REQUIRED = new LinkedHashMap<>();

    static {
        for (String name : List.of(COL_ID, COL_NAME, COL_LEVEL, COL_BRANCH, COL_STATUS, COL_ROAD, COL_LAT, COL_LNG,
                COL_BASE_DATE)) {
            REQUIRED.put(name, List.of(name));
        }
    }

    /** 운영 중인 학교만 넣는다. 폐교, 휴교는 뺀다. */
    static final String OPERATING = "운영";
    static final String BRANCH = "분교";

    public Result read(byte[] bytes) {
        List<List<String>> rows = CsvText.parse(CsvText.decode(bytes));
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("학교 파일이 비어 있음");
        }
        Map<String, Integer> columns = CsvText.columns(rows.get(0), REQUIRED, Map.of());

        List<SchoolRecord> schools = new ArrayList<>();
        int otherLevelOrClosed = 0;
        int invalid = 0;
        for (List<String> row : rows.subList(1, rows.size())) {
            if (CsvText.isBlankRow(row)) {
                continue;
            }
            Optional<SchoolLevel> level = SchoolLevel.fromLabel(CsvText.cell(row, columns, COL_LEVEL));
            if (level.isEmpty() || !OPERATING.equals(CsvText.cell(row, columns, COL_STATUS))) {
                otherLevelOrClosed++;
                continue;
            }
            Optional<SchoolRecord> school = toRecord(row, columns, level.get());
            if (school.isPresent()) {
                schools.add(school.get());
            } else {
                invalid++;
            }
        }
        return new Result(schools, otherLevelOrClosed, invalid);
    }

    private static Optional<SchoolRecord> toRecord(List<String> row, Map<String, Integer> columns, SchoolLevel level) {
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
        String road = CsvText.cell(row, columns, COL_ROAD);
        return Optional.of(new SchoolRecord(id, name, level, BRANCH.equals(CsvText.cell(row, columns, COL_BRANCH)),
                road.isEmpty() ? null : road, location.get(),
                FacilityCoordinates.parseDate(CsvText.cell(row, columns, COL_BASE_DATE))));
    }

    /**
     * @param otherLevelOrClosed 초, 중, 고가 아니거나 운영 중이 아니라서 뺀 줄
     * @param invalid            학교ID, 이름, 좌표가 없거나 잘못되어 뺀 줄
     */
    public record Result(List<SchoolRecord> schools, int otherLevelOrClosed, int invalid) {
    }
}
