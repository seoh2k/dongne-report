package io.github.seoh2k.dongnereport.trade;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DateTimeException;
import java.time.LocalDate;

import org.springframework.stereotype.Component;

import io.github.seoh2k.dongnereport.external.molit.RawTrade;

/**
 * API 응답의 문자열 값을 검사하고 저장할 형식으로 바꾼다.
 */
@Component
public class TradeNormalizer {

    public TradeRow normalize(RawTrade raw) {
        String aptSeq = required(raw.aptSeq(), "aptSeq");
        String name = required(raw.aptName(), "aptNm");
        String sggCode = required(raw.sggCode(), "sggCd");
        String umdName = required(raw.umdName(), "umdNm");

        BigDecimal area = parseArea(raw.exclusiveArea());
        return new TradeRow(
                aptSeq,
                name,
                sggCode,
                umdName,
                blankToNull(raw.jibun()),
                roadAddress(raw.roadName(), raw.roadBonbun(), raw.roadBubun()),
                optionalInt(raw.buildYear(), "buildYear"),
                dealDate(raw),
                parseAmount(raw.dealAmount()),
                area,
                area.setScale(0, RoundingMode.DOWN).intValueExact(),
                optionalInt(raw.floor(), "floor"),
                blankToNull(raw.aptDong()),
                !raw.cancelType().isBlank());
    }

    /** "111,000" → 111000 (만 원) */
    static int parseAmount(String value) {
        String digits = required(value, "dealAmount").replace(",", "").trim();
        try {
            int amount = Integer.parseInt(digits);
            if (amount <= 0) {
                throw new InvalidTradeException("거래금액이 0 이하: " + value);
            }
            return amount;
        } catch (NumberFormatException e) {
            throw new InvalidTradeException("거래금액이 숫자가 아님: " + value);
        }
    }

    private static BigDecimal parseArea(String value) {
        try {
            BigDecimal area = new BigDecimal(required(value, "excluUseAr"));
            if (area.signum() <= 0) {
                throw new InvalidTradeException("전용면적이 0 이하: " + value);
            }
            return area;
        } catch (NumberFormatException e) {
            throw new InvalidTradeException("전용면적이 숫자가 아님: " + value);
        }
    }

    private static LocalDate dealDate(RawTrade raw) {
        try {
            return LocalDate.of(
                    Integer.parseInt(required(raw.dealYear(), "dealYear")),
                    Integer.parseInt(required(raw.dealMonth(), "dealMonth")),
                    Integer.parseInt(required(raw.dealDay(), "dealDay")));
        } catch (NumberFormatException | DateTimeException e) {
            throw new InvalidTradeException(
                    "계약일이 올바르지 않음: " + raw.dealYear() + "-" + raw.dealMonth() + "-" + raw.dealDay());
        }
    }

    /** "금산로", "00091", "00000" → "금산로 91" */
    static String roadAddress(String roadName, String bonbun, String bubun) {
        if (roadName.isBlank()) {
            return null;
        }
        int main = parseOrZero(bonbun);
        if (main == 0) {
            return roadName;
        }
        int sub = parseOrZero(bubun);
        return roadName + " " + main + (sub > 0 ? "-" + sub : "");
    }

    private static int parseOrZero(String value) {
        try {
            return value.isBlank() ? 0 : Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static Integer optionalInt(String value, String field) {
        if (value.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException e) {
            throw new InvalidTradeException(field + " 값이 숫자가 아님: " + value);
        }
    }

    private static String required(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new InvalidTradeException(field + " 값이 비어 있음");
        }
        return value.trim();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
