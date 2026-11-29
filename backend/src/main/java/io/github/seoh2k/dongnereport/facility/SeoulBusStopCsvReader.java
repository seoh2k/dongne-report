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
 * 서울 열린데이터광장의 "서울시 버스정류소 위치정보" CSV를 읽는다(결정 009).
 * 실제 머리글 글자를 파일로 확인하지 못해서, 열마다 이름 후보를 여러 개 두고 못 찾으면 실제 머리글을 알려 준다.
 * 안내 페이지에는 좌표계가 WGS84라고 되어 있지만 EPSG:5179라는 표기도 함께 있다.
 * 경위도가 아니면 좌표가 서울 범위를 크게 벗어나므로, 대부분이 범위 밖이면 적재를 멈추고 좌표계를 확인하라고 알린다.
 */
@Component
public class SeoulBusStopCsvReader {

    static final String ID = "정류소ID";
    static final String NAME = "정류소명";
    static final String X = "X좌표";
    static final String Y = "Y좌표";
    static final String TYPE = "정류소타입";

    /** 서울과 경계 부근을 넉넉히 감싸는 범위. 이 밖의 좌표는 잘못된 값으로 본다 */
    static final double MIN_LAT = 37.40;
    static final double MAX_LAT = 37.73;
    static final double MIN_LNG = 126.73;
    static final double MAX_LNG = 127.21;

    private static final Map<String, List<String>> REQUIRED = new LinkedHashMap<>();
    private static final Map<String, List<String>> OPTIONAL = new LinkedHashMap<>();

    static {
        REQUIRED.put(ID, List.of("정류소ID", "정류소 ID", "NODE_ID", "노드ID", "노드 ID", "STDID", "표준ID"));
        REQUIRED.put(NAME, List.of("정류소명", "정류장명", "정류소 명", "STTN_NM"));
        REQUIRED.put(X, List.of("X좌표", "X 좌표", "경도", "GPS_X", "X"));
        REQUIRED.put(Y, List.of("Y좌표", "Y 좌표", "위도", "GPS_Y", "Y"));
        OPTIONAL.put(TYPE, List.of("정류소타입", "정류소 타입", "정류장타입", "STTN_TYPE"));
    }

    public Result read(byte[] bytes) {
        List<List<String>> rows = CsvText.parse(CsvText.decode(bytes));
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("서울 버스정류장 파일이 비어 있음");
        }
        Map<String, Integer> columns = CsvText.columns(rows.get(0), REQUIRED, OPTIONAL);

        List<SeoulBusStop> stops = new ArrayList<>();
        int invalid = 0;
        int outOfSeoul = 0;
        int notBus = 0;
        for (List<String> row : rows.subList(1, rows.size())) {
            if (CsvText.isBlankRow(row)) {
                continue;
            }
            String id = CsvText.cell(row, columns, ID);
            String name = CsvText.cell(row, columns, NAME);
            Optional<GeoPoint> location = parse(CsvText.cell(row, columns, Y), CsvText.cell(row, columns, X));
            if (id.isEmpty() || name.isEmpty() || location.isEmpty()) {
                invalid++;
                continue;
            }
            // 2026-11-02 파일에는 한강버스 선착장(정류소타입 "한강선착장")이 섞여 있다. 버스정류장이 아니므로 뺀다.
            if (CsvText.cell(row, columns, TYPE).contains("선착장")) {
                notBus++;
                continue;
            }
            if (!inSeoul(location.get())) {
                outOfSeoul++;
                continue;
            }
            stops.add(new SeoulBusStop(id, name, location.get()));
        }
        int checked = stops.size() + outOfSeoul;
        if (checked > 0 && outOfSeoul * 2 > checked) {
            throw new IllegalArgumentException("좌표 대부분이 서울 범위 밖임(" + outOfSeoul + "/" + checked
                    + "). 좌표계가 경위도(WGS84)인지 확인해 주세요");
        }
        return new Result(stops, invalid + outOfSeoul, notBus);
    }

    private static Optional<GeoPoint> parse(String lat, String lng) {
        try {
            return Optional.of(new GeoPoint(Double.parseDouble(lat.trim()), Double.parseDouble(lng.trim())));
        } catch (NullPointerException | NumberFormatException e) {
            return Optional.empty();
        }
    }

    private static boolean inSeoul(GeoPoint point) {
        return point.lat() >= MIN_LAT && point.lat() <= MAX_LAT && point.lng() >= MIN_LNG && point.lng() <= MAX_LNG;
    }

    /** 파일의 정류장 한 곳 */
    public record SeoulBusStop(String id, String name, GeoPoint location) {
    }

    /**
     * @param invalid 값이 비었거나 좌표가 잘못되어 뺀 줄
     * @param notBus  선착장처럼 버스정류장이 아니라서 뺀 줄
     */
    public record Result(List<SeoulBusStop> stops, int invalid, int notBus) {
    }
}
