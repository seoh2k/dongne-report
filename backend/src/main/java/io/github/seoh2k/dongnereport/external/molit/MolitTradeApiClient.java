package io.github.seoh2k.dongnereport.external.molit;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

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
 * 국토교통부 아파트 매매 실거래가 API 클라이언트.
 * 요청 주소에 인증키가 들어가므로 주소와 원래 예외 메시지는 로그나 예외에 남기지 않는다.
 */
@Component
public class MolitTradeApiClient implements TradeSource {

    private static final Logger log = LoggerFactory.getLogger(MolitTradeApiClient.class);
    private static final DateTimeFormatter DEAL_YMD = DateTimeFormatter.ofPattern("yyyyMM");

    private final RestClient restClient;
    private final MolitProperties properties;
    private final MolitTradeXmlParser parser;

    @Autowired
    public MolitTradeApiClient(MolitProperties properties, MolitTradeXmlParser parser) {
        this(RestClient.builder().requestFactory(requestFactory(properties)), properties, parser);
    }

    /** 테스트에서 가짜 서버에 연결한 builder를 넘길 수 있게 열어 둔다. */
    MolitTradeApiClient(RestClient.Builder builder, MolitProperties properties, MolitTradeXmlParser parser) {
        DefaultUriBuilderFactory uriFactory = new DefaultUriBuilderFactory(properties.baseUrl());
        // 인증키의 +, /, = 같은 문자까지 정확히 인코딩한다.
        uriFactory.setEncodingMode(DefaultUriBuilderFactory.EncodingMode.VALUES_ONLY);
        this.restClient = builder.uriBuilderFactory(uriFactory).build();
        this.properties = properties;
        this.parser = parser;
    }

    @Override
    public List<RawTrade> fetchMonth(String regionCode, YearMonth dealMonth) {
        if (!properties.hasServiceKey()) {
            throw new ExternalApiException("실거래 API 키가 설정되지 않음 (.env의 DATA_GO_KR_API_KEY)", false);
        }
        List<RawTrade> all = new ArrayList<>();
        int pageNo = 1;
        int totalCount;
        TradePage page;
        do {
            page = fetchPageWithRetry(regionCode, dealMonth, pageNo);
            all.addAll(page.items());
            totalCount = page.totalCount();
            pageNo++;
        } while (all.size() < totalCount && !page.items().isEmpty());

        if (all.size() != totalCount) {
            log.warn("실거래 건수가 totalCount와 다름: region={} month={} received={} total={}",
                    regionCode, dealMonth, all.size(), totalCount);
        }
        return all;
    }

    private TradePage fetchPageWithRetry(String regionCode, YearMonth dealMonth, int pageNo) {
        List<Duration> delays = properties.retryDelays();
        for (int attempt = 0; ; attempt++) {
            try {
                return parser.parse(requestPage(regionCode, dealMonth, pageNo));
            } catch (ExternalApiException e) {
                if (!e.isRetryable() || attempt >= delays.size()) {
                    throw e;
                }
                Duration delay = delays.get(attempt);
                log.warn("실거래 API 일시 오류, {}초 후 재시도 ({}/{}): {}",
                        delay.toSeconds(), attempt + 1, delays.size(), e.getMessage());
                sleep(delay);
            }
        }
    }

    private String requestPage(String regionCode, YearMonth dealMonth, int pageNo) {
        try {
            byte[] bytes = restClient.get()
                    .uri(builder -> builder
                            .path("/getRTMSDataSvcAptTradeDev")
                            .queryParam("serviceKey", "{serviceKey}")
                            .queryParam("LAWD_CD", "{regionCode}")
                            .queryParam("DEAL_YMD", "{dealYmd}")
                            .queryParam("numOfRows", "{numOfRows}")
                            .queryParam("pageNo", "{pageNo}")
                            .build(properties.serviceKey(), regionCode, dealMonth.format(DEAL_YMD),
                                    properties.pageSize(), pageNo))
                    .retrieve()
                    .body(byte[].class);
            // 공공데이터포털은 Content-Type에 charset 없이 application/xml을 보낸다.
            // 문자열로 받으면 Spring이 ISO-8859-1로 읽어 한글이 깨지므로, 바이트로 받아 UTF-8로 읽는다.
            return bytes == null ? "" : new String(bytes, StandardCharsets.UTF_8);
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            // 4xx 중에서도 본문이 공공데이터포털 오류 형식이면 그 코드로 판단한다.
            String body = e.getResponseBodyAsString(StandardCharsets.UTF_8);
            if (body.contains("OpenAPI_ServiceResponse")) {
                return body;
            }
            throw new ExternalApiException("실거래 API HTTP 오류: " + status, status >= 500 || status == 429);
        } catch (RestClientException e) {
            // 원래 메시지에는 인증키가 들어간 요청 주소가 포함될 수 있어 예외 종류만 남긴다.
            throw new ExternalApiException("실거래 API 연결 실패: " + e.getClass().getSimpleName(), true);
        }
    }

    private static SimpleClientHttpRequestFactory requestFactory(MolitProperties properties) {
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
            throw new ExternalApiException("실거래 API 재시도 대기 중 중단됨", false);
        }
    }
}
