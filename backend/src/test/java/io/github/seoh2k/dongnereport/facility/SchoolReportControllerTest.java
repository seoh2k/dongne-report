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

@WebMvcTest(SchoolReportController.class)
class SchoolReportControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    SchoolReportService service;

    @Test
    void returnsSchoolsByLevel() throws Exception {
        given(service.get(12)).willReturn(new SchoolReport(true,
                List.of(new SchoolReport.NearbySchool("가초", 312, 37.37, 126.93)),
                List.of(), List.of(), LocalDate.of(2026, 3, 20)));

        mockMvc.perform(get("/api/complexes/12/schools"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.located").value(true))
                .andExpect(jsonPath("$.elementary[0].name").value("가초"))
                .andExpect(jsonPath("$.elementary[0].distanceM").value(312))
                .andExpect(jsonPath("$.elementary[0].lat").value(37.37))
                .andExpect(jsonPath("$.middle").isEmpty())
                .andExpect(jsonPath("$.baseDate").value("2026-03-20"));
    }

    @Test
    void unknownComplexIsNotFound() throws Exception {
        given(service.get(999)).willThrow(new NotFoundException("단지를 찾을 수 없어요."));

        mockMvc.perform(get("/api/complexes/999/schools"))
                .andExpect(status().isNotFound());
    }
}
