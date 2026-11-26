package io.github.seoh2k.dongnereport.trade;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

public interface TradeReportRepository {

    /** 단지 묶음의 시군구 코드. 묶음이 없으면 빈 값이다. */
    Optional<String> findSggCode(long groupId);

    /** 이 시군구에서 수집에 성공한 가장 최근 거래월과, 그 달을 마지막으로 수집한 날짜(한국 시간). */
    Optional<LatestIngest> findLatestIngest(String sggCode);

    /** 묶음에 속한 모든 건물의 해제되지 않은 거래를 면적별로 센다. 기간은 양 끝 날짜를 포함한다. */
    List<TradeReport.AreaGroupCount> countByAreaGroup(long groupId, LocalDate from, LocalDate to);

    /** 묶음에 속한 모든 건물의 해제되지 않은 거래 중 한 면적의 거래를 최근 계약일부터 읽는다. */
    List<TradeReport.Trade> findTrades(long groupId, int areaGroup, LocalDate from, LocalDate to);

    record LatestIngest(YearMonth month, LocalDate collectedOn) {
    }
}
