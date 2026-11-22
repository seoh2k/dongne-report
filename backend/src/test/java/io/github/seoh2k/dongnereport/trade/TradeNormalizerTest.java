package io.github.seoh2k.dongnereport.trade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import io.github.seoh2k.dongnereport.external.molit.RawTrade;

class TradeNormalizerTest {

    private final TradeNormalizer normalizer = new TradeNormalizer();

    @Test
    void normalizesTrade() {
        TradeRow row = normalizer.normalize(raw("111,000", "84.97", " ", "", "00091", "00000"));

        assertThat(row.amountManwon()).isEqualTo(111000);
        assertThat(row.exclusiveArea()).isEqualByComparingTo(new BigDecimal("84.97"));
        assertThat(row.areaGroup()).isEqualTo(84);
        assertThat(row.dealDate()).isEqualTo(LocalDate.of(2026, 9, 29));
        assertThat(row.aptDong()).isNull();
        assertThat(row.cancelled()).isFalse();
        assertThat(row.roadAddress()).isEqualTo("금산로 91");
    }

    @Test
    void marksCancelledTradeAndKeepsSubBuildingNumber() {
        TradeRow row = normalizer.normalize(raw("24,600", "37.67", "1016", "O", "00122", "00003"));

        assertThat(row.cancelled()).isTrue();
        assertThat(row.aptDong()).isEqualTo("1016");
        assertThat(row.roadAddress()).isEqualTo("금산로 122-3");
    }

    @Test
    void areaGroupDropsDecimalsInsteadOfRounding() {
        assertThat(normalizer.normalize(raw("50,000", "59.99", "", "", "1", "0")).areaGroup()).isEqualTo(59);
    }

    @Test
    void rejectsInvalidAmount() {
        assertThatThrownBy(() -> normalizer.normalize(raw("abc", "84.97", "", "", "1", "0")))
                .isInstanceOf(InvalidTradeException.class);
    }

    @Test
    void baseKeyIgnoresTrailingZerosInArea() {
        TradeRow a = normalizer.normalize(raw("111,000", "84.9700", "", "", "1", "0"));
        TradeRow b = normalizer.normalize(raw("111,000", "84.97", "", "", "1", "0"));

        assertThat(a.baseKey()).isEqualTo(b.baseKey());
    }

    private static RawTrade raw(String amount, String area, String dong, String cancelType,
                                String bonbun, String bubun) {
        return new RawTrade("41410-1322", "래미안하이어스", "41410", "산본동", "1240",
                "금산로", bonbun, bubun, "2010", "2026", "9", "29",
                amount, area, "20", dong, cancelType);
    }
}
