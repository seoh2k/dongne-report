package io.github.seoh2k.dongnereport.trade;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.IntSummaryStatistics;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.seoh2k.dongnereport.common.InvalidRequestException;
import io.github.seoh2k.dongnereport.common.NotFoundException;

@Service
public class TradeReportService {

    /** 화면 설계의 "최근 3년". 기준월을 포함해 36개월이다. */
    static final int PERIOD_MONTHS = 36;
    static final int MIN_AREA_GROUP = 1;
    static final int MAX_AREA_GROUP = 999;

    private final TradeReportRepository repository;

    public TradeReportService(TradeReportRepository repository) {
        this.repository = repository;
    }

    /**
     * @param areaGroup 보고 싶은 면적. null이면 거래가 가장 많은 면적을 고른다.
     *                  기간 안에 거래가 없는 면적을 고르면 목록이 빈 결과를 준다.
     */
    @Transactional(readOnly = true)
    public TradeReport get(long groupId, Integer areaGroup) {
        if (areaGroup != null && (areaGroup < MIN_AREA_GROUP || areaGroup > MAX_AREA_GROUP)) {
            throw new InvalidRequestException(
                    "areaGroup은 " + MIN_AREA_GROUP + " 이상 " + MAX_AREA_GROUP + " 이하여야 해요.");
        }
        String sggCode = repository.findSggCode(groupId)
                .orElseThrow(() -> new NotFoundException("단지를 찾을 수 없어요."));

        TradeReportRepository.LatestIngest latest = repository.findLatestIngest(sggCode).orElse(null);
        if (latest == null) {
            // 이 지역을 한 번도 수집하지 않았다. 기간을 정할 수 없으므로 빈 결과를 준다.
            return new TradeReport(null, List.of(), areaGroup, null, List.of(), null);
        }

        TradeReport.Period period = periodFor(latest.month(), latest.collectedOn());
        List<TradeReport.AreaGroupCount> areaGroups =
                repository.countByAreaGroup(groupId, period.from(), period.to());

        Integer selected = areaGroup != null ? areaGroup
                : areaGroups.isEmpty() ? null : areaGroups.get(0).areaGroup();
        List<TradeReport.Trade> trades = selected == null ? List.of()
                : repository.findTrades(groupId, selected, period.from(), period.to());

        return new TradeReport(period, areaGroups, selected, priceRange(trades), trades, period.to());
    }

    /**
     * 기간은 마지막으로 수집한 달을 기준으로 정한다. 오늘 날짜를 기준으로 하면 수집이 늦어졌을 때 기간 끝이 비기 때문이다.
     * 끝은 그 달의 말일이지만, 그 달을 말일 전에 수집했다면 수집한 날까지만 자료가 있으므로 수집한 날로 한다.
     * 시작은 기준월을 포함해 36개월 전 달의 1일이다. 예: 2026-11 기준이면 2023-12-01부터다.
     */
    static TradeReport.Period periodFor(YearMonth latestMonth, LocalDate collectedOn) {
        LocalDate monthEnd = latestMonth.atEndOfMonth();
        LocalDate to = collectedOn != null && collectedOn.isBefore(monthEnd) ? collectedOn : monthEnd;
        LocalDate from = latestMonth.minusMonths(PERIOD_MONTHS - 1).atDay(1);
        return new TradeReport.Period(from, to);
    }

    private static TradeReport.PriceRange priceRange(List<TradeReport.Trade> trades) {
        if (trades.isEmpty()) {
            return null;
        }
        IntSummaryStatistics stats = trades.stream().mapToInt(TradeReport.Trade::amountManwon).summaryStatistics();
        return new TradeReport.PriceRange(stats.getMin(), stats.getMax());
    }
}
