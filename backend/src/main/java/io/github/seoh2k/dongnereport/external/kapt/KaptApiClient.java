package io.github.seoh2k.dongnereport.external.kapt;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.DefaultUriBuilderFactory;

import io.github.seoh2k.dongnereport.external.ExternalApiException;

/**
 * K-apt 단지 목록(AptListService4)과 기본·상세 정보(AptBasisInfoServiceV5)를 부른다.
 * 요청 주소에 인증키가 들어가므로 주소와 원래 예외 메시지는 로그나 예외에 남기지 않는다.
 */
@Component
public class KaptApiClient implements KaptSource {

    private static final Logger log = LoggerFactory.getLogger(KaptApiClient.class);
    static final String LIST_PATH = "/AptListService4/getSigunguAptList4";
    static final String BASIC_PATH = "/AptBasisInfoServiceV5/getAphusBassInfoV5";
    static final String DETAIL_PATH = "/AptBasisInfoServiceV5/getAphusDtlInfoV5";
    /** 페이지를 끝없이 넘기지 않게 막는 상한. 시군구 하나의 단지는 많아야 수백 곳이다. */
    private static final int MAX_PAGES = 30;

    private final RestClient restClient;
    private final KaptProperties properties;
    private final KaptJsonParser parser;

    @Autowired
    public KaptApiClient(KaptProperties properties, KaptJsonParser parser) {
        this(RestClient.builder().requestFactory(requestFactory(properties)), properties, parser);
    }

    /** 테스트에서 가짜 서버에 연결한 builder를 넘길 수 있게 열어 둔다. */
    KaptApiClient(RestClient.Builder builder, KaptProperties properties, KaptJsonParser parser) {
        DefaultUriBuilderFactory uriFactory = new DefaultUriBuilderFactory(properties.baseUrl());
        // 인증키의 +, /, = 같은 문자까지 정확히 인코딩한다.
        uriFactory.setEncodingMode(DefaultUriBuilderFactory.EncodingMode.VALUES_ONLY);
        this.restClient = builder.uriBuilderFactory(uriFactory).build();
        this.properties = properties;
        this.parser = parser;
    }

    @Override
    public List<KaptListItem> listBySigungu(String sggCode) {
        requireKey();
        List<KaptListItem> all = new ArrayList<>();
        int pageNo = 1;
        KaptJsonParser.ListPage page;
        do {
            int current = pageNo;
            page = withRetry(() -> parser.parseList(request(LIST_PATH, "sigunguCode", sggCode, current)));
            all.addAll(page.items());
            pageNo++;
        } while (all.size() < page.totalCount() && !page.items().isEmpty() && pageNo <= MAX_PAGES);
        return all;
    }

    @Override
    public Optional<KaptInfo> fetchInfo(String kaptCode) {
        requireKey();
        String basic = withRetry(() -> checked(request(BASIC_PATH, "kaptCode", kaptCode, null)));
        String detail = withRetry(() -> checked(request(DETAIL_PATH, "kaptCode", kaptCode, null)));
        return parser.parseInfo(basic, detail);
    }

    /** 재시도 안에서 결과 코드를 확인해야 일시 오류를 다시 시도할 수 있다. 정상이면 본문을 그대로 돌려준다. */
    private String checked(String body) {
        parser.checkResult(body);
        return body;
    }

    private void requireKey() {
        if (!properties.hasServiceKey()) {
            throw new ExternalApiException("단지 정보 API 키가 설정되지 않음 (.env의 DATA_GO_KR_API_KEY)", false);
        }
    }

    private <T> T withRetry(Supplier<T> call) {
        List<Duration> delays = properties.retryDelays();
        for (int attempt = 0; ; attempt++) {
            try {
                return call.get();
            } catch (ExternalApiException e) {
                if (!e.isRetryable() || attempt >= delays.size()) {
                    throw e;
                }
                Duration delay = delays.get(attempt);
                log.warn("단지 정보 API 일시 오류, {}초 후 재시도 ({}/{}): {}",
                        delay.toSeconds(), attempt + 1, delays.size(), e.getMessage());
                sleep(delay);
            }
        }
    }

    private String request(String path, String keyName, String keyValue, Integer pageNo) {
        try {
            byte[] bytes = restClient.get()
                    .uri(builder -> {
                        builder.path(path)
                                .queryParam("serviceKey", "{serviceKey}")
                                .queryParam(keyName, "{keyValue}");
                        if (pageNo == null) {
                            return builder.build(properties.serviceKey(), keyValue);
                        }
                        return builder.queryParam("numOfRows", "{numOfRows}")
                                .queryParam("pageNo", "{pageNo}")
                                .build(properties.serviceKey(), keyValue, properties.pageSize(), pageNo);
                    })
                    .retrieve()
                    .body(byte[].class);
            // Content-Type에 charset이 없을 수 있어 바이트로 받아 UTF-8로 읽는다(버스정류장 API와 같은 이유).
            return bytes == null ? "" : new String(bytes, StandardCharsets.UTF_8);
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            String body = e.getResponseBodyAsString(StandardCharsets.UTF_8);
            if (body.contains("OpenAPI_ServiceResponse")) {
                return body;
            }
            throw new ExternalApiException("단지 정보 API HTTP 오류: " + status, status >= 500 || status == 429);
        } catch (RestClientException e) {
            throw new ExternalApiException("단지 정보 API 연결 실패: " + e.getClass().getSimpleName(), true);
        }
    }

    private static SimpleClientHttpRequestFactory requestFactory(KaptProperties properties) {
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
            throw new ExternalApiException("단지 정보 API 재시도 대기 중 중단됨", false);
        }
    }
}
