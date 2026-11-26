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
 * 전국도시철도역사정보표준데이터를 엑셀에서 CSV로 저장한 파일을 읽는다(결정 007).
 * 공공데이터포털은 이 자료를 XLSX로만 제공한다. 엑셀의 "CSV UTF-8" 저장과 그냥 "CSV" 저장(MS949) 모두 읽는다.
 * 공공데이터포털 설명에는 역번호, 역사명, 노선번호, 노선명, 위도, 경도, 데이터기준일자 같은 항목이 있다고 되어 있지만
 * 실제 머리글 글자는 파일로 확인하지 못했다. 그래서 열마다 이름 후보를 여러 개 두고, 못 찾으면 실제 머리글을 알려 준다.
 */
@Component
public class StationCsvReader {

    static final String NAME = "역사명";
    static final String LINE = "노선명";
    static final String LAT = "위도";
    static final String LNG = "경도";
    static final String CODE = "역번호";
    static final String BASE_DATE = "데이터기준일자";

    private static final Map<String, List<String>> REQUIRED = new LinkedHashMap<>();
    private static final Map<String, List<String>> OPTIONAL = new LinkedHashMap<>();

    static {
        REQUIRED.put(NAME, List.of("역사명", "역명", "역사_명"));
        REQUIRED.put(LINE, List.of("노선명", "노선_명"));
        REQUIRED.put(LAT, List.of("역위도", "위도", "역사위도"));
        REQUIRED.put(LNG, List.of("역경도", "경도", "역사경도"));
        OPTIONAL.put(CODE, List.of("역번호", "역사_ID", "역사ID", "역코드"));
        OPTIONAL.put(BASE_DATE, List.of("데이터기준일자", "데이터기준일"));
    }

    public Result read(byte[] bytes) {
        List<List<String>> rows = CsvText.parse(CsvText.decode(bytes));
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("역 파일이 비어 있음");
        }
        Map<String, Integer> columns = CsvText.columns(rows.get(0), REQUIRED, OPTIONAL);

        List<StationRecord> stations = new ArrayList<>();
        int invalid = 0;
        for (List<String> row : rows.subList(1, rows.size())) {
            if (CsvText.isBlankRow(row)) {
                continue;
            }
            String name = CsvText.cell(row, columns, NAME);
            String line = CsvText.cell(row, columns, LINE);
            Optional<GeoPoint> location = FacilityCoordinates.parse(
                    CsvText.cell(row, columns, LAT), CsvText.cell(row, columns, LNG));
            if (name.isEmpty() || line.isEmpty() || location.isEmpty()) {
                invalid++;
                continue;
            }
            String code = CsvText.cell(row, columns, CODE);
            stations.add(new StationRecord(code.isEmpty() ? null : code, displayName(name), line, location.get(),
                    FacilityCoordinates.parseDate(CsvText.cell(row, columns, BASE_DATE))));
        }
        return new Result(stations, invalid);
    }

    /** 파일에 따라 "산본"처럼 "역"이 빠진 이름이 있어 "산본역"으로 맞춘다. 같은 역의 노선을 묶을 때 이 이름을 쓴다. */
    static String displayName(String raw) {
        String name = raw.trim();
        return name.endsWith("역") ? name : name + "역";
    }

    /** @param invalid 역 이름, 노선, 좌표가 없거나 잘못되어 뺀 줄 */
    public record Result(List<StationRecord> stations, int invalid) {
    }
}
