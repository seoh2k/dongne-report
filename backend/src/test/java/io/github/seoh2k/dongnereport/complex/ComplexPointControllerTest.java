package io.github.seoh2k.dongnereport.complex;

import static org.mockito.ArgumentMatchers.any;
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
    void returnsComplexesAndClustersInBounds() throws Exception {
        given(repository.findIn(any())).willReturn(new ComplexMapView(
                List.of(new ComplexPoint(14, "래미안하이어스", 37.3693, 126.9369)),
                List.of(new ComplexCluster(128, 37.35, 126.95))));

        mockMvc.perform(get("/api/complexes/locations")
                        .param("swLat", "37.30").param("swLng", "126.88")
                        .param("neLat", "37.40").param("neLng", "127.00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.complexes[0].id").value(14))
                .andExpect(jsonPath("$.complexes[0].name").value("래미안하이어스"))
                .andExpect(jsonPath("$.clusters[0].count").value(128))
                .andExpect(jsonPath("$.clusters[0].lat").value(37.35));
    }

    @Test
    void missingBoundsIsBadRequestInKorean() throws Exception {
        mockMvc.perform(get("/api/complexes/locations"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("swLat 값이 필요해요."));
    }

    @Test
    void invertedBoundsIsBadRequest() throws Exception {
        mockMvc.perform(get("/api/complexes/locations")
                        .param("swLat", "37.40").param("swLng", "126.88")
                        .param("neLat", "37.30").param("neLng", "127.00"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("지도 범위의 남서쪽 좌표가 북동쪽보다 작아야 해요."));
    }

    @Test
    void tooWideBoundsIsBadRequest() throws Exception {
        mockMvc.perform(get("/api/complexes/locations")
                        .param("swLat", "30").param("swLng", "120")
                        .param("neLat", "40").param("neLng", "132"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("지도 범위가 너무 넓어요."));
    }
}
