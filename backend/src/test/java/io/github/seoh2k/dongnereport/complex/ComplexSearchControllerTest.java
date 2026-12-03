package io.github.seoh2k.dongnereport.complex;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import io.github.seoh2k.dongnereport.common.InvalidRequestException;

@WebMvcTest(ComplexSearchController.class)
class ComplexSearchControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    ComplexSearchService service;

    @Test
    void returnsSearchResultsAsJson() throws Exception {
        given(service.search("래미안", null)).willReturn(List.of(
                new ComplexSearchResult(12, "래미안하이어스", "군포시", "산본동", "금산로 91", 2010)));

        mockMvc.perform(get("/api/complexes").param("query", "래미안"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(12))
                .andExpect(jsonPath("$[0].name").value("래미안하이어스"))
                .andExpect(jsonPath("$[0].regionName").value("군포시"))
                .andExpect(jsonPath("$[0].dongName").value("산본동"))
                .andExpect(jsonPath("$[0].roadAddress").value("금산로 91"))
                .andExpect(jsonPath("$[0].buildYear").value(2010));
    }

    @Test
    void invalidRequestBecomesProblemDetail() throws Exception {
        given(service.search(any(), any())).willThrow(new InvalidRequestException("두 글자 이상 입력해 주세요."));

        mockMvc.perform(get("/api/complexes").param("query", "래"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("두 글자 이상 입력해 주세요."));
    }

    @Test
    void nonNumericLimitIsBadRequest() throws Exception {
        mockMvc.perform(get("/api/complexes").param("query", "래미안").param("limit", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("limit 값의 형식이 올바르지 않아요."));
    }

    @Test
    void unexpectedErrorHidesDetails() throws Exception {
        given(service.search(any(), any())).willThrow(new IllegalStateException("DB 비밀번호가 틀림"));

        mockMvc.perform(get("/api/complexes").param("query", "래미안"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("잠시 후 다시 시도해 주세요."));
    }
}
