package io.github.seoh2k.dongnereport.external.kakao;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import io.github.seoh2k.dongnereport.common.GeoPoint;
import io.github.seoh2k.dongnereport.external.ExternalApiException;
import io.github.seoh2k.dongnereport.external.geocode.Geocoder;

/**
 * 카카오 로컬 API의 주소 검색으로 좌표를 받는다.
 * 인증키는 헤더로 보낸다. 키와 원래 예외 메시지는 로그나 예외에 남기지 않는다.
 */
@Component
public class KakaoGeocodeClient implements Geocoder {

    private static final Logger log = LoggerFactory.getLogger(KakaoGeocodeClient.class);

    private final RestClient restClient;
    private final KakaoProperties properties;

    @Autowired
    public KakaoGeocodeClient(KakaoProperties properties) {
        this(RestClient.builder().requestFactory(requestFactory(properties)), properties);
    }

    /** 테스트에서 가짜 서버에 연결한 builder를 넘길 수 있게 열어 둔다. */
    KakaoGeocodeClient(RestClient.Builder builder, KakaoProperties properties) {
        this.restClient = builder.baseUrl(properties.baseUrl()).build();
        this.properties = properties;
    }

    @Override
    public String source() {
        return "KAKAO";
    }

    @Override
    public Optional<GeoPoint> geocode(String address) {
        if (!properties.hasRestApiKey()) {
            throw new ExternalApiException("카카오 API 키가 설정되지 않음 (.env의 KAKAO_REST_API_KEY)", false);
        }
        List<Duration> delays = properties.retryDelays();
        for (int attempt = 0; ; attempt++) {
            try {
                return toPoint(request(address));
            } catch (ExternalApiException e) {
                if (!e.isRetryable() || attempt >= delays.size()) {
                    throw e;
                }
                Duration delay = delays.get(attempt);
                log.warn("카카오 API 일시 오류, {}초 후 재시도 ({}/{}): {}",
                        delay.toSeconds(), attempt + 1, delays.size(), e.getMessage());
                sleep(delay);
            }
        }
    }

    private AddressResponse request(String address) {
        try {
            AddressResponse response = restClient.get()
                    .uri(builder -> builder
                            .path("/v2/local/search/address.json")
                            .queryParam("query", "{query}")
                            .queryParam("analyze_type", "exact")
                            .build(address))
                    .header("Authorization", "KakaoAK " + properties.restApiKey())
                    .retrieve()
                    .body(AddressResponse.class);
            if (response == null || response.documents() == null) {
                throw new ExternalApiException("카카오 API 응답 형식이 올바르지 않음: documents 없음", false);
            }
            return response;
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            // 401(키 오류), 400(요청 오류)은 다시 해도 같다. 429(호출 한도)와 5xx는 잠시 뒤 다시 시도한다.
            throw new ExternalApiException("카카오 API HTTP 오류: " + status, status >= 500 || status == 429);
        } catch (RestClientException e) {
            throw new ExternalApiException("카카오 API 연결 실패: " + e.getClass().getSimpleName(), true);
        }
    }

    /** 주소가 정확히 맞는 결과가 없으면 documents가 빈 배열로 온다. 여러 개면 첫 결과를 쓴다. */
    private static Optional<GeoPoint> toPoint(AddressResponse response) {
        if (response.documents().isEmpty()) {
            return Optional.empty();
        }
        Document first = response.documents().get(0);
        GeoPoint point;
        try {
            // 카카오 응답의 x는 경도, y는 위도다.
            point = new GeoPoint(Double.parseDouble(first.y()), Double.parseDouble(first.x()));
        } catch (NullPointerException | NumberFormatException e) {
            throw new ExternalApiException("카카오 API 응답 형식이 올바르지 않음: 좌표가 숫자가 아님", false);
        }
        if (!point.withinKorea()) {
            throw new ExternalApiException("카카오 API 좌표가 국내 범위를 벗어남", false);
        }
        return Optional.of(point);
    }

    private static SimpleClientHttpRequestFactory requestFactory(KakaoProperties properties) {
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
            throw new ExternalApiException("카카오 API 재시도 대기 중 중단됨", false);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AddressResponse(List<Document> documents) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Document(String x, String y) {
    }
}
