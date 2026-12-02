package io.github.seoh2k.dongnereport.complex;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * K-apt 주소를 실거래 단지(complex)의 주소 칸과 같은 형식으로 바꾼다. 두 자료를 주소로 잇기 위해서다(결정 002).
 * <ul>
 *   <li>지번 주소 "경기도 군포시 당동 960-4 용호마을동문아파트" → 법정동 "당동", 지번 "960-4"</li>
 *   <li>도로명 주소 "경기도 군포시 용호1로46번길 3" → "용호1로46번길 3"</li>
 * </ul>
 */
public final class KaptAddress {

    private static final Pattern JIBUN = Pattern.compile("^산?\\d+(-\\d+)?$");
    private static final Pattern ROAD = Pattern.compile("(\\S+(?:로|길))\\s+(?:지하\\s*)?(\\d+(?:-\\d+)?)(?=\\s|$|,|\\()");

    /** @param umdName 법정동. 읍·면 아래 리는 "봉담읍 동화리"처럼 읍·면을 붙인다 */
    public record Jibun(String umdName, String jibun) {
    }

    private KaptAddress() {
    }

    public static Optional<Jibun> jibun(String address) {
        if (address == null) {
            return Optional.empty();
        }
        String[] tokens = address.strip().split("\\s+");
        for (int i = 1; i < tokens.length; i++) {
            if (JIBUN.matcher(tokens[i]).matches()) {
                String umd = tokens[i - 1];
                if (i >= 2 && (tokens[i - 2].endsWith("읍") || tokens[i - 2].endsWith("면"))) {
                    umd = tokens[i - 2] + " " + umd;
                }
                return Optional.of(new Jibun(umd, tokens[i]));
            }
        }
        return Optional.empty();
    }

    public static Optional<String> road(String roadAddress) {
        if (roadAddress == null) {
            return Optional.empty();
        }
        Matcher matcher = ROAD.matcher(roadAddress.strip());
        String found = null;
        while (matcher.find()) {
            found = matcher.group(1) + " " + matcher.group(2);
        }
        return Optional.ofNullable(found);
    }
}
