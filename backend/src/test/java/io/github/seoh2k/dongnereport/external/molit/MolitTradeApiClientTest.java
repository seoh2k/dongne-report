package io.github.seoh2k.dongnereport.external.molit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.YearMonth;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import io.github.seoh2k.dongnereport.external.ExternalApiException;

class MolitTradeApiClientTest {

    /** +, /, = 가 들어간 키. 그대로 보내면 서버에서 +가 공백으로 바뀐다. */
    private static final String KEY = "ab+cd/ef==";
    private static final String ENCODED_KEY = "ab%2Bcd%2Fef%3D%3D";

    private MockRestServiceServer server;
    private MolitTradeApiClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        MolitProperties properties = new MolitProperties(
                "https://example.test/molit", KEY, 1000,
                List.of(Duration.ZERO, Duration.ZERO), Duration.ofSeconds(1), Duration.ofSeconds(1));
        client = new MolitTradeApiClient(builder, properties, new MolitTradeXmlParser());
    }

    @Test
    void encodesKeyStrictlyAndSendsRegionAndMonth() throws IOException {
        server.expect(once(), request -> {
                    String query = request.getURI().getRawQuery();
                    assertThat(query).contains("serviceKey=" + ENCODED_KEY);
                    assertThat(query).contains("LAWD_CD=41410");
                    assertThat(query).contains("DEAL_YMD=202609");
                })
                .andRespond(withSuccess(resource("/molit/trade-page.xml"), MediaType.APPLICATION_XML));

        List<RawTrade> trades = client.fetchMonth("41410", YearMonth.of(2026, 9));

        assertThat(trades).hasSize(2);
        // 응답 헤더에 charset이 없어도 한글이 깨지지 않아야 한다.
        assertThat(trades.get(0).aptName()).isEqualTo("래미안하이어스");
        assertThat(trades.get(0).umdName()).isEqualTo("산본동");
        server.verify();
    }

    @Test
    void retriesWhenBodyIsErrorEvenWithHttp200() throws IOException {
        String errorBody = "<OpenAPI_ServiceResponse><cmmMsgHeader><errMsg>HTTP_ERROR</errMsg>"
                + "<returnReasonCode>04</returnReasonCode></cmmMsgHeader></OpenAPI_ServiceResponse>";
        server.expect(once(), request -> { })
                .andRespond(withSuccess(errorBody, MediaType.APPLICATION_XML));
        server.expect(once(), request -> { })
                .andRespond(withSuccess(resource("/molit/trade-page.xml"), MediaType.APPLICATION_XML));

        List<RawTrade> trades = client.fetchMonth("41410", YearMonth.of(2026, 9));

        assertThat(trades).hasSize(2);
        server.verify();
    }

    @Test
    void givesUpAfterRetriesWithoutLeakingKey() {
        server.expect(times(3), request -> { }).andRespond(withServerError());

        assertThatThrownBy(() -> client.fetchMonth("41410", YearMonth.of(2026, 9)))
                .isInstanceOf(ExternalApiException.class)
                .hasMessageContaining("500")
                .hasMessageNotContaining(KEY)
                .hasMessageNotContaining(ENCODED_KEY);
        server.verify();
    }

    @Test
    void failsFastWithoutKey() {
        MolitProperties noKey = new MolitProperties(
                "https://example.test/molit", " ", 1000, List.of(), Duration.ofSeconds(1), Duration.ofSeconds(1));
        MolitTradeApiClient clientWithoutKey =
                new MolitTradeApiClient(RestClient.builder(), noKey, new MolitTradeXmlParser());

        assertThatThrownBy(() -> clientWithoutKey.fetchMonth("41410", YearMonth.of(2026, 9)))
                .isInstanceOf(ExternalApiException.class)
                .hasMessageContaining("DATA_GO_KR_API_KEY");
    }

    private String resource(String path) throws IOException {
        try (InputStream in = getClass().getResourceAsStream(path)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
