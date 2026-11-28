package io.github.seoh2k.dongnereport.complex;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 시군구 코드(실거래 API의 LAWD_CD, 법정동 코드 앞 5자리)를 주소 앞에 붙일 이름으로 바꾼다.
 * 실거래 자료에는 시군구 코드만 있고 이름이 없다.
 *
 * <p>경기도의 일반구(예: 수원시 영통구)는 구 이름을 빼고 시 이름까지만 붙인다(결정 009).
 * 도로명과 지번은 시 안에서 거의 겹치지 않고, 구가 새로 생기거나 바뀌어도(부천시, 화성시)
 * 주소 변환이 흔들리지 않기 때문이다.
 *
 * <p>목록은 실제 실거래 API 호출로 거래가 나오는지 확인해서 정했다. 수집 대상은
 * application.properties의 dongne.ingest.trade.region-codes이고, 그 코드는 모두 여기 있어야 한다.
 */
public final class RegionNames {

    private static final Map<String, String> NAMES = build();

    private RegionNames() {
    }

    public static Optional<String> of(String sggCode) {
        return Optional.ofNullable(NAMES.get(sggCode));
    }

    public static Set<String> codes() {
        return NAMES.keySet();
    }

    private static Map<String, String> build() {
        Map<String, String> names = new LinkedHashMap<>();
        seoul(names);
        gyeonggi(names);
        return Collections.unmodifiableMap(names);
    }

    private static void seoul(Map<String, String> names) {
        String[][] gu = {
                {"11110", "종로구"}, {"11140", "중구"}, {"11170", "용산구"}, {"11200", "성동구"},
                {"11215", "광진구"}, {"11230", "동대문구"}, {"11260", "중랑구"}, {"11290", "성북구"},
                {"11305", "강북구"}, {"11320", "도봉구"}, {"11350", "노원구"}, {"11380", "은평구"},
                {"11410", "서대문구"}, {"11440", "마포구"}, {"11470", "양천구"}, {"11500", "강서구"},
                {"11530", "구로구"}, {"11545", "금천구"}, {"11560", "영등포구"}, {"11590", "동작구"},
                {"11620", "관악구"}, {"11650", "서초구"}, {"11680", "강남구"}, {"11710", "송파구"},
                {"11740", "강동구"},
        };
        for (String[] entry : gu) {
            names.put(entry[0], "서울특별시 " + entry[1]);
        }
    }

    private static void gyeonggi(Map<String, String> names) {
        // 일반구가 있는 시는 구 코드마다 시 이름을 붙인다.
        String[][] cities = {
                {"41111", "수원시"}, {"41113", "수원시"}, {"41115", "수원시"}, {"41117", "수원시"},
                {"41131", "성남시"}, {"41133", "성남시"}, {"41135", "성남시"},
                {"41150", "의정부시"},
                {"41171", "안양시"}, {"41173", "안양시"},
                // 부천시: 2016년에 구를 없앴다가 2024년에 다시 만들었다. 옛 코드와 새 코드를 모두 둔다.
                {"41190", "부천시"}, {"41192", "부천시"}, {"41194", "부천시"}, {"41196", "부천시"},
                {"41210", "광명시"}, {"41220", "평택시"}, {"41250", "동두천시"},
                {"41271", "안산시"}, {"41273", "안산시"},
                {"41281", "고양시"}, {"41285", "고양시"}, {"41287", "고양시"},
                {"41290", "과천시"}, {"41310", "구리시"}, {"41360", "남양주시"}, {"41370", "오산시"},
                {"41390", "시흥시"}, {"41410", "군포시"}, {"41430", "의왕시"}, {"41450", "하남시"},
                {"41461", "용인시"}, {"41463", "용인시"}, {"41465", "용인시"},
                {"41480", "파주시"}, {"41500", "이천시"}, {"41550", "안성시"}, {"41570", "김포시"},
                // 화성시: 일반구가 새로 생겼을 수 있어 옛 코드와 새 코드 후보를 모두 둔다.
                {"41590", "화성시"}, {"41591", "화성시"}, {"41593", "화성시"}, {"41595", "화성시"},
                {"41597", "화성시"},
                {"41610", "광주시"}, {"41630", "양주시"}, {"41650", "포천시"}, {"41670", "여주시"},
                {"41800", "연천군"}, {"41820", "가평군"}, {"41830", "양평군"},
        };
        for (String[] entry : cities) {
            names.put(entry[0], "경기도 " + entry[1]);
        }
    }
}
