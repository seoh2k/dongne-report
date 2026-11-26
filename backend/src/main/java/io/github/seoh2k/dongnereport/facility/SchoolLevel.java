package io.github.seoh2k.dongnereport.facility;

import java.util.Arrays;
import java.util.Optional;

/** 리포트에 보여주는 학교급. DB에는 이름(ELEMENTARY 등)으로 저장한다. */
public enum SchoolLevel {

    ELEMENTARY("초등학교"),
    MIDDLE("중학교"),
    HIGH("고등학교");

    /** 학교 파일의 학교급구분 값 */
    private final String label;

    SchoolLevel(String label) {
        this.label = label;
    }

    /** 특수학교, 각종학교 같은 값은 빈 값이다. 리포트에 넣지 않는다. */
    public static Optional<SchoolLevel> fromLabel(String label) {
        if (label == null) {
            return Optional.empty();
        }
        String trimmed = label.trim();
        return Arrays.stream(values()).filter(level -> level.label.equals(trimmed)).findFirst();
    }
}
