package io.github.seoh2k.dongnereport.facility;

import java.util.Optional;
import java.util.Set;

/**
 * 주변 생활시설의 종류(결정 012). 상가는 상권업종소분류코드로 나눈다.
 * 코드는 상가(상권)정보 2026-09 파일(경기)로 확인했다.
 */
public enum AmenityKind {
    CLINIC,
    PHARMACY,
    CONVENIENCE,
    PARK;

    static final String CONVENIENCE_CODE = "G20405";
    static final String PHARMACY_CODE = "G21501";
    /** 병원(Q101)과 의원(Q102) 중 생활 의료로 보기 어려운 요양병원, 방사선 진단/병리 검사 의원은 뺀다 */
    static final Set<String> CLINIC_EXCLUDED = Set.of("Q10105", "Q10212");

    /** 상권업종소분류코드로 종류를 정한다. 대상이 아니면 빈 값 */
    static Optional<AmenityKind> fromStoreCode(String code) {
        if (code == null) {
            return Optional.empty();
        }
        if (code.equals(CONVENIENCE_CODE)) {
            return Optional.of(CONVENIENCE);
        }
        if (code.equals(PHARMACY_CODE)) {
            return Optional.of(PHARMACY);
        }
        if ((code.startsWith("Q101") || code.startsWith("Q102")) && !CLINIC_EXCLUDED.contains(code)) {
            return Optional.of(CLINIC);
        }
        return Optional.empty();
    }
}
