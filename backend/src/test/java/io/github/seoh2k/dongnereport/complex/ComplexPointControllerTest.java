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

@WebMvcTest(ComplexPointController.class)
class ComplexPointControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    ComplexPointRepository repository;

    @MockitoBean
    ComplexDetailService detailService;

    @Test
    void returnsAllComplexPoints() throws Exception {
        given(repository.findAll()).willReturn(List.of(new ComplexPoint(14, "래미안하이어스", 37.3693, 126.9369)));

        mockMvc.perform(get("/api/complexes/locations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(14))
                .andExpect(jsonPath("$[0].name").value("래미안하이어스"))
                .andExpect(jsonPath("$[0].lat").value(37.3693))
                .andExpect(jsonPath("$[0].lng").value(126.9369));
    }
}
