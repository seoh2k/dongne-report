package io.github.seoh2k.dongnereport.trade;

import java.time.LocalDate;
import java.util.List;

/**
 * 리포트의 실거래 항목. 해제된 거래는 모두 뺀다.
 * 거래의 동(apt_dong)은 개인정보 원칙에 따라 담지 않는다.
 *
 * @param period            조회 기간. 이 지역을 아직 수집하지 않았으면 null이다.
 * @param areaGroups        기간 안의 면적별 거래 수. 거래가 많은 순서다.
 * @param selectedAreaGroup 목록을 보여주는 면적. 거래가 하나도 없으면 null이다.
 * @param priceRange        선택한 면적의 기간 내 최저와 최고 금액. 거래가 없으면 null이다.
 * @param trades            선택한 면적의 거래. 최근 계약일부터. 차트와 목록이 같이 쓴다.
 * @param baseDate          자료 기준일. 마지막으로 수집한 날짜이며, period.to와 같다.
 */
public record TradeReport(
        Period period,
        List<AreaGroupCount> areaGroups,
        Integer selectedAreaGroup,
        PriceRange priceRange,
        List<Trade> trades,
        LocalDate baseDate) {

    public record Period(LocalDate from, LocalDate to) {
    }

    public record AreaGroupCount(int areaGroup, int count) {
    }

    public record PriceRange(int minManwon, int maxManwon) {
    }

    public record Trade(LocalDate dealDate, int amountManwon, double exclusiveArea, Integer floor) {
    }
}
