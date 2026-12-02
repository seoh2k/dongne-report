package io.github.seoh2k.dongnereport.external.kapt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import io.github.seoh2k.dongnereport.external.ExternalApiException;

/** 응답 예는 2026-12-02 실제 호출 응답의 모양을 따라 만들었다. 단지 이름과 값은 실제와 다를 수 있다. */
class KaptJsonParserTest {

    private final KaptJsonParser parser = new KaptJsonParser();

    private static final String BASIC = """
            {"response":{"body":{"item":{"kaptCode":"A1","kaptName":"가단지","kaptAddr":"경기도 군포시 당동 960-4 가단지",
              "codeHeatNm":"지역난방","kaptDongCnt":"1","kaptdaCnt":%s,"codeHallNm":"계단식",
              "doroJuso":"경기도 군포시 용호1로46번길 3","kaptUsedate":"20030218","hoCnt":90,"bjdCode":"4141010100",
              "kaptTopFloor":16}},
             "header":{"resultCode":"00","resultMsg":"NORMAL SERVICE."}}}
            """;
    private static final String DETAIL = """
            {"response":{"body":{"item":{"kaptCode":"A1","kaptdPcnt":"26","kaptdPcntu":"74"}},
             "header":{"resultCode":"00","resultMsg":"NORMAL SERVICE."}}}
            """;

    @Test
    void readsList() {
        KaptJsonParser.ListPage page = parser.parseList("""
                {"response":{"body":{"items":[
                  {"kaptCode":"A1","kaptName":"가단지","bjdCode":"4141010100","as1":"경기도"},
                  {"kaptCode":"A2","kaptName":"나단지","bjdCode":"4141010200","as1":"경기도"}],
                  "numOfRows":2,"pageNo":1,"totalCount":98},
                 "header":{"resultCode":"00","resultMsg":"NORMAL SERVICE."}}}
                """);

        assertThat(page.totalCount()).isEqualTo(98);
        assertThat(page.items()).containsExactly(
                new KaptListItem("A1", "가단지", "4141010100"),
                new KaptListItem("A2", "나단지", "4141010200"));
    }

    @Test
    void readsBasicAndDetailTogether() {
        KaptInfo info = parser.parseInfo(BASIC.formatted("90.0"), DETAIL).orElseThrow();

        assertThat(info).isEqualTo(new KaptInfo("A1", "가단지", "4141010100", "경기도 군포시 당동 960-4 가단지",
                "경기도 군포시 용호1로46번길 3", 90, 1, 16, LocalDate.of(2003, 2, 18), "지역난방", "계단식", 26, 74));
    }

    @Test
    void usesHoCountWhenHouseholdCountIsZero() {
        assertThat(parser.parseInfo(BASIC.formatted("0.0"), DETAIL).orElseThrow().householdCount()).isEqualTo(90);
    }

    @Test
    void unknownCodeGivesItemFullOfNulls() {
        String empty = """
                {"response":{"body":{"item":{"kaptCode":null,"kaptName":null}},
                 "header":{"resultCode":"00","resultMsg":"NORMAL SERVICE."}}}
                """;

        assertThat(parser.parseInfo(empty, empty)).isEmpty();
    }

    @Test
    void applicationErrorWithShortCodeIsRetryable() {
        String body = """
                {"response":{"body":{"items":[]},"header":{"resultCode":"1","resultMsg":"APPLICATION_ERROR"}}}
                """;

        assertThatThrownBy(() -> parser.parseList(body))
                .isInstanceOfSatisfying(ExternalApiException.class, e -> assertThat(e.isRetryable()).isTrue());
    }

    @Test
    void unregisteredKeyFromGatewayIsNotRetryable() {
        String body = """
                <OpenAPI_ServiceResponse><cmmMsgHeader><errMsg>SERVICE ERROR</errMsg>
                <returnAuthMsg>SERVICE_KEY_IS_NOT_REGISTERED_ERROR</returnAuthMsg>
                <returnReasonCode>30</returnReasonCode></cmmMsgHeader></OpenAPI_ServiceResponse>
                """;

        assertThatThrownBy(() -> parser.parseList(body))
                .isInstanceOfSatisfying(ExternalApiException.class, e -> {
                    assertThat(e.isRetryable()).isFalse();
                    assertThat(e.getMessage()).contains("30");
                });
    }

    @Test
    void gatewayErrorInJsonUsesReasonCode() {
        String httpError = """
                {"OpenAPI_ServiceResponse":{"cmmMsgHeader":{"errMsg":"HTTP_ERROR","returnAuthMsg":"HTTP 에러",
                  "returnReasonCode":"04"}}}
                """;
        String keyError = httpError.replace("\"04\"", "\"30\"");

        assertThatThrownBy(() -> parser.parseInfo(httpError, httpError))
                .isInstanceOfSatisfying(ExternalApiException.class, e -> {
                    assertThat(e.isRetryable()).isTrue();
                    assertThat(e.getMessage()).contains("HTTP_ERROR", "04");
                });
        assertThatThrownBy(() -> parser.parseList(keyError))
                .isInstanceOfSatisfying(ExternalApiException.class, e -> assertThat(e.isRetryable()).isFalse());
    }

    @Test
    void brokenJsonIsRetryable() {
        assertThatThrownBy(() -> parser.parseList("{\"response\":"))
                .isInstanceOfSatisfying(ExternalApiException.class, e -> assertThat(e.isRetryable()).isTrue());
    }
}
