package io.github.seoh2k.dongnereport.complex;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import io.github.seoh2k.dongnereport.common.NotFoundException;

@WebMvcTest(ComplexDetailController.class)
class ComplexDetailControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    ComplexDetailService service;

    @Test
    void returnsDetailWithNullsForMissingValues() throws Exception {
        given(service.get(12)).willReturn(
                new ComplexDetail(12, "래미안하이어스", "경기도 군포시 금산로 91", 2010, null, null));

        mockMvc.perform(get("/api/complexes/12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(12))
                .andExpect(jsonPath("$.name").value("래미안하이어스"))
                .andExpect(jsonPath("$.roadAddress").value("경기도 군포시 금산로 91"))
                .andExpect(jsonPath("$.buildYear").value(2010))
                .andExpect(jsonPath("$.info").isEmpty())
                .andExpect(jsonPath("$.location").isEmpty());
    }

    @Test
    void returnsKaptInfoWithDatesAsText() throws Exception {
        ComplexInfo info = new ComplexInfo(90, 1, 16, LocalDate.of(2003, 2, 18), "지역난방", "계단식", 100,
                LocalDate.of(2026, 12, 2));
        given(service.get(12)).willReturn(
                new ComplexDetail(12, "용호마을동문", "경기도 군포시 용호1로46번길 3", 2003, info, null));

        mockMvc.perform(get("/api/complexes/12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.householdCount").value(90))
                .andExpect(jsonPath("$.info.parkingCount").value(100))
                .andExpect(jsonPath("$.info.approvalDate").value("2003-02-18"))
                .andExpect(jsonPath("$.info.baseDate").value("2026-12-02"));
    }

    @Test
    void unknownComplexIsNotFound() throws Exception {
        given(service.get(999)).willThrow(new NotFoundException("단지를 찾을 수 없어요."));

        mockMvc.perform(get("/api/complexes/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("단지를 찾을 수 없어요."));
    }

    @Test
    void nonNumericIdIsBadRequest() throws Exception {
        mockMvc.perform(get("/api/complexes/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("id 값의 형식이 올바르지 않아요."));
    }
}
