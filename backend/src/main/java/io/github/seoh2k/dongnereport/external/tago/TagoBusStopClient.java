package io.github.seoh2k.dongnereport.external.tago;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.DefaultUriBuilderFactory;

import io.github.seoh2k.dongnereport.common.GeoPoint;
import io.github.seoh2k.dongnereport.external.ExternalApiException;

/**
 * TAGO 버스정류소정보의 좌표기반근접정류소 목록 조회(getCrdntPrxmtSttnList).
 * 요청 주소에 인증키가 들어가므로 주소와 원래 예외 메시지는 로그나 예외에 남기지 않는다.
 */
@Component
public class TagoBusStopClient implements BusStopSource {

    private static final Logger log = LoggerFactory.getLogger(TagoBusStopClient.class);
    /** 페이지를 끝없이 넘기지 않게 막는 상한. 반경 500m 안 정류장은 많아야 수십 곳이다. */
    private static final int MAX_PAGES = 10;

    private final RestClient restClient;
    private final TagoProperties properties;
    private final TagoBusStopXmlParser parser;

    @Autowired
    public TagoBusStopClient(TagoProperties properties, TagoBusStopXmlParser parser) {
        this(RestClient.builder().requestFactory(requestFactory(properties)), properties, parser);
    }

    /** 테스트에서 가짜 서버에 연결한 builder를 넘길 수 있게 열어 둔다. */
    TagoBusStopClient(RestClient.Builder builder, TagoProperties properties, TagoBusStopXmlParser parser) {
        DefaultUriBuilderFactory uriFactory = new DefaultUriBuilderFactory(properties.baseUrl());
        // 인증키의 +, /, = 같은 문자까지 정확히 인코딩한다.
        uriFactory.setEncodingMode(DefaultUriBuilderFactory.EncodingMode.VALUES_ONLY);
        this.restClient = builder.uriBuilderFactory(uriFactory).build();
        this.properties = properties;
        this.parser = parser;
    }

    @Override
    public List<RawBusStop> fetchNear(GeoPoint point) {
        if (!properties.hasServiceKey()) {
            throw new ExternalApiException("버스정류장 API 키가 설정되지 않음 (.env의 DATA_GO_KR_API_KEY)", false);
        }
        List<RawBusStop> all = new ArrayList<>();
        int pageNo = 1;
        TagoBusStopXmlParser.Page page;
        do {
            page = fetchPageWithRetry(point, pageNo);
            all.addAll(page.items());
            pageNo++;
        } while (all.size() < page.totalCount() && !page.items().isEmpty() && pageNo <= MAX_PAGES);
        return all;
    }

    private TagoBusStopXmlParser.Page fetchPageWithRetry(GeoPoint point, int pageNo) {
        List<Duration> delays = properties.retryDelays();
        for (int attempt = 0; ; attempt++) {
            try {
                return parser.parse(requestPage(point, pageNo));
            } catch (ExternalApiException e) {
                if (!e.isRetryable() || attempt >= delays.size()) {
                    throw e;
                }
                Duration delay = delays.get(attempt);
                log.warn("버스정류장 API 일시 오류, {}초 후 재시도 ({}/{}): {}",
                        delay.toSeconds(), attempt + 1, delays.size(), e.getMessage());
                sleep(delay);
            }
        }
    }

    private String requestPage(GeoPoint point, int pageNo) {
        try {
            byte[] bytes = restClient.get()
                    .uri(builder -> builder
                            .path("/getCrdntPrxmtSttnList")
                            .queryParam("serviceKey", "{serviceKey}")
                            .queryParam("gpsLati", "{lat}")
                            .queryParam("gpsLong", "{lng}")
                            .queryParam("numOfRows", "{numOfRows}")
                            .queryParam("pageNo", "{pageNo}")
                            .queryParam("_type", "xml")
                            .build(properties.serviceKey(), format(point.lat()), format(point.lng()),
                                    properties.pageSize(), pageNo))
                    .retrieve()
                    .body(byte[].class);
            // 공공데이터포털은 Content-Type에 charset 없이 application/xml을 보낸다.
            // 문자열로 받으면 Spring이 ISO-8859-1로 읽어 한글이 깨지므로, 바이트로 받아 UTF-8로 읽는다.
            return bytes == null ? "" : new String(bytes, StandardCharsets.UTF_8);
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            String body = e.getResponseBodyAsString(StandardCharsets.UTF_8);
            if (body.contains("OpenAPI_ServiceResponse")) {
                return body;
            }
            throw new ExternalApiException("버스정류장 API HTTP 오류: " + status, status >= 500 || status == 429);
        } catch (RestClientException e) {
            throw new ExternalApiException("버스정류장 API 연결 실패: " + e.getClass().getSimpleName(), true);
        }
    }

    /** 소수 7자리면 약 1cm 단위라 충분하다. 지역 설정에 따라 쉼표가 들어가지 않게 Locale.ROOT를 쓴다. */
    private static String format(double value) {
        return String.format(Locale.ROOT, "%.7f", value);
    }

    private static SimpleClientHttpRequestFactory requestFactory(TagoProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.connectTimeout());
        factory.setReadTimeout(properties.readTimeout());
        return factory;
    }

    private static void sleep(Duration delay) {
        try {
            Thread.sleep(delay.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ExternalApiException("버스정류장 API 재시도 대기 중 중단됨", false);
        }
    }
}
