package io.github.seoh2k.dongnereport.external.kapt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import io.github.seoh2k.dongnereport.external.ExternalApiException;

class KaptApiClientTest {

    private static final String KEY = "ab+cd/ef==";
    private static final String ENCODED_KEY = "ab%2Bcd%2Fef%3D%3D";
    private static final String APP_ERROR = """
            {"response":{"body":{"items":[]},"header":{"resultCode":"1","resultMsg":"APPLICATION_ERROR"}}}
            """;

    private MockRestServiceServer server;

    private KaptApiClient client(String key) {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        KaptProperties properties = new KaptProperties("https://example.test/1613000", key, 1,
                List.of(Duration.ZERO, Duration.ZERO), Duration.ofSeconds(1), Duration.ofSeconds(1));
        return new KaptApiClient(builder, properties, new KaptJsonParser());
    }

    private static String listPage(String code) {
        return """
                {"response":{"body":{"items":[{"kaptCode":"%s","kaptName":"단지","bjdCode":"4141010100"}],
                  "numOfRows":1,"pageNo":1,"totalCount":2},"header":{"resultCode":"00","resultMsg":"OK"}}}
                """.formatted(code);
    }

    @Test
    void readsAllListPagesWithEncodedKey() {
        KaptApiClient client = client(KEY);
        server.expect(once(), request -> {
                    assertThat(request.getURI().getPath()).isEqualTo("/1613000/AptListService4/getSigunguAptList4");
                    String query = request.getURI().getRawQuery();
                    assertThat(query).contains("serviceKey=" + ENCODED_KEY, "sigunguCode=41410", "pageNo=1");
                })
                .andRespond(withSuccess(listPage("A1"), MediaType.APPLICATION_JSON));
        server.expect(once(), request -> assertThat(request.getURI().getRawQuery()).contains("pageNo=2"))
                .andRespond(withSuccess(listPage("A2"), MediaType.APPLICATION_JSON));

        assertThat(client.listBySigungu("41410")).extracting(KaptListItem::kaptCode).containsExactly("A1", "A2");
        server.verify();
    }

    @Test
    void retriesApplicationErrorSentWithHttp200() {
        KaptApiClient client = client(KEY);
        server.expect(once(), request -> { })
                .andRespond(withSuccess(APP_ERROR, MediaType.APPLICATION_JSON));
        server.expect(once(), request -> { })
                .andRespond(withSuccess("""
                        {"response":{"body":{"item":{"kaptCode":"A1","kaptName":"단지","hoCnt":10}},
                         "header":{"resultCode":"00","resultMsg":"OK"}}}
                        """, MediaType.APPLICATION_JSON));
        server.expect(once(), request -> assertThat(request.getURI().getPath()).endsWith("/getAphusDtlInfoV5"))
                .andRespond(withSuccess("""
                        {"response":{"body":{"item":{"kaptCode":"A1","kaptdPcnt":"3"}},
                         "header":{"resultCode":"00","resultMsg":"OK"}}}
                        """, MediaType.APPLICATION_JSON));

        KaptInfo info = client.fetchInfo("A1").orElseThrow();

        assertThat(info.householdCount()).isEqualTo(10);
        assertThat(info.parkingGround()).isEqualTo(3);
        server.verify();
    }

    @Test
    void missingKeyStopsWithoutCalling() {
        KaptApiClient client = client("");

        assertThatThrownBy(() -> client.listBySigungu("41410"))
                .isInstanceOfSatisfying(ExternalApiException.class, e -> assertThat(e.isRetryable()).isFalse());
        server.verify();
    }
}
