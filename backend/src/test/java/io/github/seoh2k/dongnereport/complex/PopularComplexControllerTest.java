package io.github.seoh2k.dongnereport.complex;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(PopularComplexController.class)
class PopularComplexControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    PopularComplexRepository repository;

    @MockitoBean
    ComplexDetailService detailService;

    @Test
    void returnsPopularComplexes() throws Exception {
        given(repository.findTop(5)).willReturn(List.of(
                new PopularComplex(14, "래미안하이어스", "산본동", "금산로 91", 2010, 42)));

        mockMvc.perform(get("/api/complexes/popular"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(14))
                .andExpect(jsonPath("$[0].tradeCount").value(42));
    }

    @Test
    void capsLimitAtTen() throws Exception {
        given(repository.findTop(10)).willReturn(List.of());

        mockMvc.perform(get("/api/complexes/popular").param("limit", "50")).andExpect(status().isOk());
    }

    @Test
    void rejectsLimitBelowOne() throws Exception {
        mockMvc.perform(get("/api/complexes/popular").param("limit", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("limit은 1 이상이어야 해요."));
    }
}
