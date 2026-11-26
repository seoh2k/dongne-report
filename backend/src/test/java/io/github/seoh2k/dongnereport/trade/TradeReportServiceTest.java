package io.github.seoh2k.dongnereport.trade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import io.github.seoh2k.dongnereport.common.InvalidRequestException;
import io.github.seoh2k.dongnereport.common.NotFoundException;

class TradeReportServiceTest {

    private static final LocalDate D = LocalDate.of(2026, 11, 10);

    /** 테스트마다 값을 바꿔 끼우는 가짜 저장소 */
    private final FakeRepository repository = new FakeRepository();
    private final TradeReportService service = new TradeReportService(repository);

    @Test
    void periodEndsOnCollectionDayWhenMonthIsNotOver() {
        TradeReport.Period period = TradeReportService.periodFor(YearMonth.of(2026, 11), LocalDate.of(2026, 11, 22));

        assertThat(period.from()).isEqualTo(LocalDate.of(2023, 12, 1));
        assertThat(period.to()).isEqualTo(LocalDate.of(2026, 11, 22));
    }

    @Test
    void periodEndsOnMonthEndWhenCollectedAfterMonth() {
        TradeReport.Period period = TradeReportService.periodFor(YearMonth.of(2026, 10), LocalDate.of(2026, 11, 3));

        assertThat(period.from()).isEqualTo(LocalDate.of(2023, 11, 1));
        assertThat(period.to()).isEqualTo(LocalDate.of(2026, 10, 31));
    }

    @Test
    void selectsAreaWithMostTradesByDefault() {
        repository.areaGroups = List.of(new TradeReport.AreaGroupCount(84, 41), new TradeReport.AreaGroupCount(59, 17));
        repository.trades = List.of(trade(111000), trade(92000), trade(105000));

        TradeReport report = service.get(1, null);

        assertThat(report.selectedAreaGroup()).isEqualTo(84);
        assertThat(repository.requestedAreaGroup).isEqualTo(84);
        assertThat(report.priceRange()).isEqualTo(new TradeReport.PriceRange(92000, 111000));
        assertThat(report.baseDate()).isEqualTo(report.period().to());
    }

    @Test
    void usesRequestedArea() {
        repository.areaGroups = List.of(new TradeReport.AreaGroupCount(84, 41), new TradeReport.AreaGroupCount(59, 17));

        service.get(1, 59);

        assertThat(repository.requestedAreaGroup).isEqualTo(59);
    }

    @Test
    void areaWithoutTradesGivesEmptyListAndNoPriceRange() {
        repository.areaGroups = List.of(new TradeReport.AreaGroupCount(84, 41));
        repository.trades = List.of();

        TradeReport report = service.get(1, 114);

        assertThat(report.selectedAreaGroup()).isEqualTo(114);
        assertThat(report.trades()).isEmpty();
        assertThat(report.priceRange()).isNull();
    }

    @Test
    void complexWithoutTradesHasNoSelection() {
        TradeReport report = service.get(1, null);

        assertThat(report.areaGroups()).isEmpty();
        assertThat(report.selectedAreaGroup()).isNull();
        assertThat(report.trades()).isEmpty();
        assertThat(repository.requestedAreaGroup).isNull();
    }

    @Test
    void regionNeverCollectedGivesEmptyReport() {
        repository.latest = Optional.empty();

        TradeReport report = service.get(1, null);

        assertThat(report.period()).isNull();
        assertThat(report.baseDate()).isNull();
        assertThat(report.trades()).isEmpty();
    }

    @Test
    void unknownComplexIsNotFound() {
        repository.sggCode = Optional.empty();

        assertThatThrownBy(() -> service.get(999, null))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("단지를 찾을 수 없어요.");
    }

    @Test
    void rejectsAreaOutOfRange() {
        assertThatThrownBy(() -> service.get(1, 0)).isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> service.get(1, 1000)).isInstanceOf(InvalidRequestException.class);
    }

    private static TradeReport.Trade trade(int amount) {
        return new TradeReport.Trade(D, amount, 84.97, 10);
    }

    private static class FakeRepository implements TradeReportRepository {
        Optional<String> sggCode = Optional.of("41410");
        Optional<LatestIngest> latest = Optional.of(new LatestIngest(YearMonth.of(2026, 11), LocalDate.of(2026, 11, 22)));
        List<TradeReport.AreaGroupCount> areaGroups = List.of();
        List<TradeReport.Trade> trades = List.of();
        Integer requestedAreaGroup;

        @Override
        public Optional<String> findSggCode(long groupId) {
            return sggCode;
        }

        @Override
        public Optional<LatestIngest> findLatestIngest(String sggCode) {
            return latest;
        }

        @Override
        public List<TradeReport.AreaGroupCount> countByAreaGroup(long groupId, LocalDate from, LocalDate to) {
            return areaGroups;
        }

        @Override
        public List<TradeReport.Trade> findTrades(long groupId, int areaGroup, LocalDate from, LocalDate to) {
            requestedAreaGroup = areaGroup;
            return trades;
        }
    }
}
