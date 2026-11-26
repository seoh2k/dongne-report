package io.github.seoh2k.dongnereport.external.kakao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import io.github.seoh2k.dongnereport.common.GeoPoint;
import io.github.seoh2k.dongnereport.external.ExternalApiException;

class KakaoGeocodeClientTest {

    /** 카카오 주소 검색 응답에서 필요한 부분만 남긴 예. x가 경도, y가 위도다. */
    private static final String FOUND = """
            {"meta":{"total_count":1},
             "documents":[{"address_name":"경기 군포시 산본동 1150","x":"126.9369","y":"37.3693"}]}
            """;
    private static final String EMPTY = """
            {"meta":{"total_count":0},"documents":[]}
            """;

    private MockRestServiceServer server;
    private KakaoGeocodeClient client;

    @BeforeEach
    void setUp() {
        client = clientWithKey("test-key");
    }

    private KakaoGeocodeClient clientWithKey(String key) {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        KakaoProperties properties = new KakaoProperties("https://example.test", key,
                List.of(Duration.ZERO, Duration.ZERO), Duration.ofSeconds(1), Duration.ofSeconds(1));
        return new KakaoGeocodeClient(builder, properties);
    }

    @Test
    void sendsKeyInHeaderAndAddressInQuery() {
        server.expect(once(), request -> {
                    assertThat(request.getURI().getPath()).isEqualTo("/v2/local/search/address.json");
                    String query = URLDecoder.decode(request.getURI().getRawQuery(), StandardCharsets.UTF_8);
                    assertThat(query).contains("query=경기도 군포시 금산로 91");
                    assertThat(query).contains("analyze_type=exact");
                    assertThat(query).doesNotContain("test-key");
                })
                .andExpect(header("Authorization", "KakaoAK test-key"))
                .andRespond(withSuccess(FOUND, MediaType.APPLICATION_JSON));

        Optional<GeoPoint> point = client.geocode("경기도 군포시 금산로 91");

        assertThat(point).contains(new GeoPoint(37.3693, 126.9369));
        server.verify();
    }

    @Test
    void emptyDocumentsMeansNotFound() {
        server.expect(once(), request -> { }).andRespond(withSuccess(EMPTY, MediaType.APPLICATION_JSON));

        assertThat(client.geocode("없는 주소")).isEmpty();
    }

    @Test
    void retriesServerErrorThenSucceeds() {
        server.expect(times(2), request -> { }).andRespond(withServerError());
        server.expect(once(), request -> { }).andRespond(withSuccess(FOUND, MediaType.APPLICATION_JSON));

        assertThat(client.geocode("경기도 군포시 금산로 91")).isPresent();
        server.verify();
    }

    @Test
    void unauthorizedIsNotRetried() {
        server.expect(once(), request -> { }).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> client.geocode("경기도 군포시 금산로 91"))
                .isInstanceOf(ExternalApiException.class)
                .satisfies(e -> assertThat(((ExternalApiException) e).isRetryable()).isFalse())
                .hasMessageNotContaining("test-key");
        server.verify();
    }

    @Test
    void pointOutsideKoreaIsRejected() {
        server.expect(once(), request -> { }).andRespond(withSuccess("""
                {"documents":[{"x":"0","y":"0"}]}
                """, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.geocode("경기도 군포시 금산로 91"))
                .isInstanceOf(ExternalApiException.class)
                .hasMessageContaining("국내 범위");
    }

    @Test
    void missingKeyFailsWithoutCalling() {
        KakaoGeocodeClient noKey = clientWithKey("");

        assertThatThrownBy(() -> noKey.geocode("경기도 군포시 금산로 91"))
                .isInstanceOf(ExternalApiException.class)
                .hasMessageContaining("KAKAO_REST_API_KEY");
        server.verify();
    }
}
