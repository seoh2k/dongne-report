package io.github.seoh2k.dongnereport.complex;

import java.util.regex.Pattern;

/**
 * 실거래 단지 이름에서 동 번호와 지번 표시를 지워 사용자에게 보여줄 이름을 만든다.
 * 예: "대원칸타빌(104동,105동)" → "대원칸타빌", "덕산101동(901-1)" → "덕산", "동아(900)" → "동아"
 * 동 앞에 숫자나 영문이 있을 때만 동 번호로 보므로 "백두(극동)" 같은 이름은 그대로 둔다.
 */
public final class ComplexNameNormalizer {

    /** 동 번호: 1~3자리 숫자 또는 영문 대문자 한 글자 */
    private static final String BUILDING = "(?:[0-9]{1,3}|[A-Z])";

    /** 괄호 안 동 표시: (102동) (103,104동) (104동,105동) (351~359동) (A동) */
    private static final Pattern BUILDING_IN_PARENS =
            Pattern.compile("\\((?:" + BUILDING + "[,~]?\\s*)+동(?:,\\s*" + BUILDING + "동)*\\)");

    /** 괄호 안 호 표시: (1,2호) */
    private static final Pattern UNIT_IN_PARENS = Pattern.compile("\\([0-9,\\s]+호\\)");

    /** 이름 끝이나 괄호 앞의 동 표시: 거성에이플101동, 신안A동, 덕산101동(901-1) */
    private static final Pattern BUILDING_SUFFIX = Pattern.compile(BUILDING + "동(?=$|\\()");

    /** 지번 괄호: (900) (16-2) */
    private static final Pattern LOT_IN_PARENS = Pattern.compile("\\([0-9]+(?:-[0-9]+)?\\)");

    private ComplexNameNormalizer() {
    }

    public static String displayName(String name) {
        String result = BUILDING_IN_PARENS.matcher(name).replaceAll("");
        result = UNIT_IN_PARENS.matcher(result).replaceAll("");
        result = BUILDING_SUFFIX.matcher(result).replaceAll("");
        result = LOT_IN_PARENS.matcher(result).replaceAll("");
        result = result.trim();
        return result.isEmpty() ? name.trim() : result;
    }
}
