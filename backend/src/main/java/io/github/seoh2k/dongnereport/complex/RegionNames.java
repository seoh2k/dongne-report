package io.github.seoh2k.dongnereport.complex;

import java.util.Map;
import java.util.Optional;

/**
 * 시군구 코드를 "경기도 군포시" 같은 이름으로 바꾼다.
 * 실거래 자료에는 시군구 코드만 있고 이름이 없다. 지금은 수집 지역이 군포시 하나라서 코드에 둔다.
 * 수집 지역을 넓히면 법정동 코드 자료로 테이블을 만들어 옮긴다.
 */
public final class RegionNames {

    private static final Map<String, String> NAMES = Map.of(
            "41410", "경기도 군포시");

    private RegionNames() {
    }

    public static Optional<String> of(String sggCode) {
        return Optional.ofNullable(NAMES.get(sggCode));
    }
}
