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

@WebMvcTest(AmenityReportController.class)
class AmenityReportControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    AmenityReportService service;

    @Test
    void returnsCategories() throws Exception {
        AmenityReport.Category empty = new AmenityReport.Category(0, null, List.of());
        given(service.get(12)).willReturn(new AmenityReport(true,
                new AmenityReport.Category(5, new AmenityReport.Place("가내과", null, null, 120, 37.35, 126.94),
                        List.of(new AmenityReport.Specialty("INTERNAL_PEDIATRIC", 2))),
                empty, empty,
                new AmenityReport.Category(1, new AmenityReport.Place("중앙공원", "근린공원", 12500.0, 230, 37.35, 126.94),
                        List.of()),
                LocalDate.of(2026, 9, 30), LocalDate.of(2026, 3, 13)));

        mockMvc.perform(get("/api/complexes/12/amenities"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.located").value(true))
                .andExpect(jsonPath("$.clinic.countWithin500m").value(5))
                .andExpect(jsonPath("$.clinic.nearest.name").value("가내과"))
                .andExpect(jsonPath("$.clinic.specialties[0].key").value("INTERNAL_PEDIATRIC"))
                .andExpect(jsonPath("$.pharmacy.nearest").isEmpty())
                .andExpect(jsonPath("$.park.nearest.detail").value("근린공원"))
                .andExpect(jsonPath("$.park.nearest.areaM2").value(12500.0))
                .andExpect(jsonPath("$.storeBaseDate").value("2026-09-30"));
    }

    @Test
    void unknownComplexIs404() throws Exception {
        given(service.get(99)).willThrow(new NotFoundException("단지를 찾을 수 없어요."));

        mockMvc.perform(get("/api/complexes/99/amenities")).andExpect(status().isNotFound());
    }
}
