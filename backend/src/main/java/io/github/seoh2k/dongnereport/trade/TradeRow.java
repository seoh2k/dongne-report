package io.github.seoh2k.dongnereport.trade;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 검사와 변환을 마친 거래 한 건 */
public record TradeRow(
        String aptSeq,
        String complexName,
        String sggCode,
        String umdName,
        String jibun,
        String roadAddress,
        Integer buildYear,
        LocalDate dealDate,
        int amountManwon,
        BigDecimal exclusiveArea,
        int areaGroup,
        Integer floor,
        String aptDong,
        boolean cancelled) {

    /**
     * 중복 판별용 키. 같은 날 다른 동에서 같은 조건의 거래가 있을 수 있어 동을 넣는다.
     * 해제 여부는 나중에 바뀌므로 넣지 않는다.
     */
    public String baseKey() {
        return String.join("|",
                aptSeq,
                dealDate.toString(),
                Integer.toString(amountManwon),
                exclusiveArea.stripTrailingZeros().toPlainString(),
                floor == null ? "" : floor.toString(),
                aptDong == null ? "" : aptDong);
    }
}
