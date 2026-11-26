package io.github.seoh2k.dongnereport.facility;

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

@WebMvcTest(TransitReportController.class)
class TransitReportControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    TransitReportService service;

    @Test
    void returnsStationsAndBusSummary() throws Exception {
        given(service.get(12)).willReturn(new TransitReport(true,
                List.of(new TransitReport.Station("금정역", List.of("1호선", "4호선"), 800, 37.37, 126.94)),
                new TransitReport.Bus(1, 88, List.of(new TransitReport.Stop("가 정류장", 88, 37.36, 126.94))),
                LocalDate.of(2024, 12, 31), LocalDate.of(2026, 11, 2)));

        mockMvc.perform(get("/api/complexes/12/transit"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.located").value(true))
                .andExpect(jsonPath("$.stations[0].name").value("금정역"))
                .andExpect(jsonPath("$.stations[0].lines[1]").value("4호선"))
                .andExpect(jsonPath("$.stations[0].distanceM").value(800))
                .andExpect(jsonPath("$.bus.countWithin500m").value(1))
                .andExpect(jsonPath("$.bus.nearestDistanceM").value(88))
                .andExpect(jsonPath("$.bus.stops[0].name").value("가 정류장"))
                .andExpect(jsonPath("$.stationBaseDate").value("2024-12-31"))
                .andExpect(jsonPath("$.busBaseDate").value("2026-11-02"));
    }

    @Test
    void unknownComplexIsNotFound() throws Exception {
        given(service.get(999)).willThrow(new NotFoundException("단지를 찾을 수 없어요."));

        mockMvc.perform(get("/api/complexes/999/transit")).andExpect(status().isNotFound());
    }
}
