package io.github.seoh2k.dongnereport.facility;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Component;

import io.github.seoh2k.dongnereport.common.CsvText;
import io.github.seoh2k.dongnereport.common.GeoPoint;

/**
 * 전국도시공원정보표준데이터 CSV를 읽는다(결정 012). 열 이름은 공공데이터포털 CSV 내려받기의 열 목록(2026-12-03)으로 확인했다.
 * 전국 약 1만 9천 곳이라 한 번에 읽는다.
 */
@Component
public class ParkCsvReader {

    static final String COL_ID = "관리번호";
    static final String COL_NAME = "공원명";
    static final String COL_TYPE = "공원구분";
    static final String COL_LAT = "위도";
    static final String COL_LNG = "경도";
    static final String COL_AREA = "공원면적";
    static final String COL_BASE_DATE = "데이터기준일자";
    private static final Map<String, List<String>> REQUIRED = new LinkedHashMap<>();

    static {
        for (String name : List.of(COL_ID, COL_NAME, COL_TYPE, COL_LAT, COL_LNG, COL_AREA, COL_BASE_DATE)) {
            REQUIRED.put(name, List.of(name));
        }
    }

    /** 생활 공원으로 보기 어려운 구분은 뺀다 */
    static final Set<String> EXCLUDED_TYPES = Set.of("묘지공원");

    public Result read(byte[] bytes) {
        List<List<String>> rows = CsvText.parse(CsvText.decode(bytes));
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("공원 파일이 비어 있음");
        }
        Map<String, Integer> columns = CsvText.columns(rows.get(0), REQUIRED, Map.of());

        List<AmenityRecord> parks = new ArrayList<>();
        int excluded = 0;
        int invalid = 0;
        for (List<String> row : rows.subList(1, rows.size())) {
            if (CsvText.isBlankRow(row)) {
                continue;
            }
            if (EXCLUDED_TYPES.contains(CsvText.cell(row, columns, COL_TYPE))) {
                excluded++;
                continue;
            }
            Optional<AmenityRecord> park = toRecord(row, columns);
            if (park.isPresent()) {
                parks.add(park.get());
            } else {
                invalid++;
            }
        }
        return new Result(parks, excluded, invalid);
    }

    private static Optional<AmenityRecord> toRecord(List<String> row, Map<String, Integer> columns) {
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
        String type = CsvText.cell(row, columns, COL_TYPE);
        return Optional.of(new AmenityRecord(AmenitySource.PARK, StoreCsvReader.truncate(id, 40), AmenityKind.PARK,
                type.isEmpty() ? null : StoreCsvReader.truncate(type, 40), StoreCsvReader.truncate(name, 200),
                location.get(), parseArea(CsvText.cell(row, columns, COL_AREA)),
                FacilityCoordinates.parseDate(CsvText.cell(row, columns, COL_BASE_DATE))));
    }

    /** 면적이 비었거나 0 이하면 모르는 것으로 본다 */
    static Double parseArea(String raw) {
        try {
            double area = Double.parseDouble(raw.replace(",", "").trim());
            return area > 0 ? area : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * @param excluded 묘지공원처럼 생활 공원이 아니라서 뺀 줄
     * @param invalid  관리번호, 이름, 좌표가 없거나 잘못되어 뺀 줄
     */
    public record Result(List<AmenityRecord> parks, int excluded, int invalid) {
    }
}
