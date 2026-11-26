package io.github.seoh2k.dongnereport.complex;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 실거래 단지의 주소 조각을 "경기도 군포시 금산로 91" 같은 전체 주소로 만든다.
 * 실거래 자료에는 시도와 시군구 이름이 없어서 RegionNames로 붙인다.
 */
public final class ComplexAddress {

    private ComplexAddress() {
    }

    /** "경기도 군포시 금산로 91". 도로명이 없으면 빈 값 */
    public static Optional<String> road(String sggCode, String roadAddress) {
        if (isBlank(roadAddress)) {
            return Optional.empty();
        }
        return Optional.of(join(RegionNames.of(sggCode).orElse(null), roadAddress.trim()));
    }

    /** "경기도 군포시 금정동 875". 법정동이 없으면 빈 값. 지번이 없으면 법정동까지만 */
    public static Optional<String> jibun(String sggCode, String umdName, String jibun) {
        if (isBlank(umdName)) {
            return Optional.empty();
        }
        return Optional.of(join(RegionNames.of(sggCode).orElse(null), umdName.trim(),
                isBlank(jibun) ? null : jibun.trim()));
    }

    /** 화면에 보여줄 주소. 도로명을 먼저 쓰고, 없으면 법정동과 지번으로 쓴다. */
    public static String display(String sggCode, String umdName, String jibun, String roadAddress) {
        return road(sggCode, roadAddress)
                .or(() -> jibun(sggCode, umdName, jibun))
                .orElse(RegionNames.of(sggCode).orElse(""));
    }

    private static String join(String... parts) {
        List<String> present = new ArrayList<>();
        for (String part : parts) {
            if (part != null) {
                present.add(part);
            }
        }
        return String.join(" ", present);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
