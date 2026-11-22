package io.github.seoh2k.dongnereport.trade;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import io.github.seoh2k.dongnereport.IntegrationTest;
import io.github.seoh2k.dongnereport.external.molit.RawTrade;

@IntegrationTest
class TradeSaveServiceTest {

    @Autowired
    TradeSaveService saveService;

    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void cleanTables() {
        jdbc.sql("TRUNCATE apt_trade, complex, complex_group RESTART IDENTITY CASCADE").update();
    }

    @Test
    void savingSameMonthTwiceDoesNotDuplicate() {
        List<RawTrade> month = List.of(trade("111,000", "20", "", ""), trade("98,000", "7", "", ""));

        MonthSaveResult first = saveService.saveMonth(month);
        MonthSaveResult second = saveService.saveMonth(month);

        assertThat(first.inserted()).isEqualTo(2);
        assertThat(second.inserted()).isZero();
        assertThat(second.unchanged()).isEqualTo(2);
        assertThat(count("apt_trade")).isEqualTo(2);
        assertThat(count("complex")).isEqualTo(1);
        assertThat(jdbc.sql("SELECT g.name FROM complex c JOIN complex_group g ON g.id = c.group_id")
                .query(String.class).single()).isEqualTo("래미안하이어스");
    }

    @Test
    void laterCancellationUpdatesExistingTrade() {
        saveService.saveMonth(List.of(trade("111,000", "20", "", "")));

        MonthSaveResult result = saveService.saveMonth(List.of(trade("111,000", "20", "", "O")));

        assertThat(result.updated()).isEqualTo(1);
        assertThat(count("apt_trade")).isEqualTo(1);
        assertThat(jdbc.sql("SELECT cancelled FROM apt_trade").query(Boolean.class).single()).isTrue();
    }

    @Test
    void identicalTradesInSameMonthAreKeptSeparately() {
        List<RawTrade> month = List.of(trade("111,000", "20", "", ""), trade("111,000", "20", "", ""));

        saveService.saveMonth(month);
        saveService.saveMonth(month);

        assertThat(count("apt_trade")).isEqualTo(2);
    }

    @Test
    void differentDongMakesDifferentTrade() {
        saveService.saveMonth(List.of(trade("111,000", "20", "101", ""), trade("111,000", "20", "102", "")));

        assertThat(count("apt_trade")).isEqualTo(2);
    }

    @Test
    void invalidTradeIsSkippedAndOthersAreSaved() {
        MonthSaveResult result = saveService.saveMonth(List.of(trade("abc", "20", "", ""), trade("98,000", "7", "", "")));

        assertThat(result.skipped()).isEqualTo(1);
        assertThat(result.inserted()).isEqualTo(1);
    }

    private long count(String table) {
        return jdbc.sql("SELECT count(*) FROM " + table).query(Long.class).single();
    }

    private static RawTrade trade(String amount, String floor, String dong, String cancelType) {
        return new RawTrade("41410-1322", "래미안하이어스", "41410", "산본동", "1240",
                "금산로", "00091", "00000", "2010", "2026", "9", "29",
                amount, "84.97", floor, dong, cancelType);
    }
}
