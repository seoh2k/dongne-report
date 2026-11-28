package io.github.seoh2k.dongnereport.external.tago;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import io.github.seoh2k.dongnereport.common.GeoPoint;
import io.github.seoh2k.dongnereport.external.ExternalApiException;

class TagoBusStopClientTest {

    private static final String KEY = "ab+cd/ef==";
    private static final String ENCODED_KEY = "ab%2Bcd%2Fef%3D%3D";
    private static final GeoPoint POINT = new GeoPoint(37.3557, 126.9466);

    private MockRestServiceServer server;
    private TagoBusStopClient client;

    @BeforeEach
    void setUp() {
        client = clientWithKey(KEY, 1);
    }

    private TagoBusStopClient clientWithKey(String key, int pageSize) {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        TagoProperties properties = new TagoProperties("https://example.test/tago", key, pageSize,
                List.of(Duration.ZERO, Duration.ZERO), Duration.ofSeconds(1), Duration.ofSeconds(1));
        return new TagoBusStopClient(builder, properties, new TagoBusStopXmlParser());
    }

    private static String page(int pageNo, String nodeId) {
        return """
                <response><header><resultCode>00</resultCode><resultMsg>OK</resultMsg></header>
                <body><items><item><citycode>31160</citycode><gpslati>37.356</gpslati><gpslong>126.947</gpslong>
                <nodeid>%s</nodeid><nodenm>정류장</nodenm></item></items>
                <numOfRows>1</numOfRows><pageNo>%d</pageNo><totalCount>2</totalCount></body></response>
                """.formatted(nodeId, pageNo);
    }

    @Test
    void sendsCoordinatesAndEncodedKeyAndReadsAllPages() {
        server.expect(once(), request -> {
                    String query = request.getURI().getRawQuery();
                    assertThat(request.getURI().getPath()).endsWith("/getCrdntPrxmtSttnList");
                    assertThat(query).contains("serviceKey=" + ENCODED_KEY);
                    assertThat(query).contains("gpsLati=37.3557000");
                    assertThat(query).contains("gpsLong=126.9466000");
                    assertThat(query).contains("pageNo=1");
                    assertThat(query).contains("_type=xml");
                })
                .andRespond(withSuccess(page(1, "A"), MediaType.APPLICATION_XML));
        server.expect(once(), request -> assertThat(request.getURI().getRawQuery()).contains("pageNo=2"))
                .andRespond(withSuccess(page(2, "B"), MediaType.APPLICATION_XML));

        List<RawBusStop> stops = client.fetchNear(POINT);

        assertThat(stops).extracting(RawBusStop::nodeId).containsExactly("A", "B");
        server.verify();
    }

    @Test
    void readsKoreanNameAsUtf8WhenServerSendsNoCharset() {
        // 실제 TAGO 응답은 Content-Type이 charset 없는 application/xml이다(2026-11-28 확인).
        TagoBusStopClient single = clientWithKey(KEY, 100);
        server.expect(once(), request -> { }).andRespond(withSuccess("""
                <response><header><resultCode>00</resultCode><resultMsg>OK</resultMsg></header>
                <body><items><item><citycode>31160</citycode><gpslati>37.3687</gpslati><gpslong>126.9368</gpslong>
                <nodeid>GGB225000091</nodeid><nodenm>산본래미안아파트</nodenm></item></items>
                <numOfRows>100</numOfRows><pageNo>1</pageNo><totalCount>1</totalCount></body></response>
                """, MediaType.APPLICATION_XML));

        assertThat(single.fetchNear(POINT)).extracting(RawBusStop::name).containsExactly("산본래미안아파트");
        server.verify();
    }

    @Test
    void retriesServerError() {
        TagoBusStopClient single = clientWithKey(KEY, 100);
        server.expect(times(2), request -> { }).andRespond(withServerError());
        server.expect(once(), request -> { }).andRespond(withSuccess("""
                <response><header><resultCode>00</resultCode></header>
                <body><items/><totalCount>0</totalCount></body></response>
                """, MediaType.APPLICATION_XML));

        assertThat(single.fetchNear(POINT)).isEmpty();
        server.verify();
    }

    @Test
    void missingKeyFailsWithoutCalling() {
        TagoBusStopClient noKey = clientWithKey(" ", 100);

        assertThatThrownBy(() -> noKey.fetchNear(POINT))
                .isInstanceOf(ExternalApiException.class)
                .hasMessageContaining("DATA_GO_KR_API_KEY");
        server.verify();
    }
}
