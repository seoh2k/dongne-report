package io.github.seoh2k.dongnereport.external.molit;

/**
 * 실거래 API의 거래 한 건. 값은 응답 그대로의 문자열이며, 비어 있으면 빈 문자열이다.
 */
public record RawTrade(
        String aptSeq,
        String aptName,
        String sggCode,
        String umdName,
        String jibun,
        String roadName,
        String roadBonbun,
        String roadBubun,
        String buildYear,
        String dealYear,
        String dealMonth,
        String dealDay,
        String dealAmount,
        String exclusiveArea,
        String floor,
        String aptDong,
        String cancelType) {
}
