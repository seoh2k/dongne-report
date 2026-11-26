package io.github.seoh2k.dongnereport.trade;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import io.github.seoh2k.dongnereport.common.NotFoundException;

@WebMvcTest(TradeReportController.class)
class TradeReportControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    TradeReportService service;

    @Test
    void returnsTradeReportAsJson() throws Exception {
        LocalDate to = LocalDate.of(2026, 11, 22);
        given(service.get(12, 84)).willReturn(new TradeReport(
                new TradeReport.Period(LocalDate.of(2023, 12, 1), to),
                List.of(new TradeReport.AreaGroupCount(84, 41)),
                84,
                new TradeReport.PriceRange(92000, 111000),
                List.of(new TradeReport.Trade(LocalDate.of(2026, 9, 29), 111000, 84.97, 20)),
                to));

        mockMvc.perform(get("/api/complexes/12/trades").param("areaGroup", "84"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.period.from").value("2023-12-01"))
                .andExpect(jsonPath("$.period.to").value("2026-11-22"))
                .andExpect(jsonPath("$.areaGroups[0].areaGroup").value(84))
                .andExpect(jsonPath("$.areaGroups[0].count").value(41))
                .andExpect(jsonPath("$.selectedAreaGroup").value(84))
                .andExpect(jsonPath("$.priceRange.minManwon").value(92000))
                .andExpect(jsonPath("$.trades[0].dealDate").value("2026-09-29"))
                .andExpect(jsonPath("$.trades[0].amountManwon").value(111000))
                .andExpect(jsonPath("$.trades[0].exclusiveArea").value(84.97))
                .andExpect(jsonPath("$.trades[0].floor").value(20))
                .andExpect(jsonPath("$.trades[0].aptDong").doesNotExist())
                .andExpect(jsonPath("$.baseDate").value("2026-11-22"));
    }

    @Test
    void unknownComplexIsNotFound() throws Exception {
        given(service.get(999, null)).willThrow(new NotFoundException("단지를 찾을 수 없어요."));

        mockMvc.perform(get("/api/complexes/999/trades"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("단지를 찾을 수 없어요."));
    }

    @Test
    void nonNumericAreaIsBadRequest() throws Exception {
        mockMvc.perform(get("/api/complexes/12/trades").param("areaGroup", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("areaGroup 값의 형식이 올바르지 않아요."));
    }
}
