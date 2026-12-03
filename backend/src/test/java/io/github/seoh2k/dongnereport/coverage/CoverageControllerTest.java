package io.github.seoh2k.dongnereport.coverage;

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

@WebMvcTest(CoverageController.class)
class CoverageControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    CoverageService service;

    @Test
    void returnsLabelAndRegions() throws Exception {
        given(service.coverage()).willReturn(new Coverage("군포시", List.of("경기도 군포시")));

        mockMvc.perform(get("/api/coverage"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.label").value("군포시"))
                .andExpect(jsonPath("$.regions[0]").value("경기도 군포시"));
    }

    @Test
    void sendsNullLabelWhenNothingCollected() throws Exception {
        given(service.coverage()).willReturn(new Coverage(null, List.of()));

        mockMvc.perform(get("/api/coverage"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.label").doesNotExist())
                .andExpect(jsonPath("$.regions").isEmpty());
    }
}
