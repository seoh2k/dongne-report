package io.github.seoh2k.dongnereport.external.tago;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** 국토교통부 TAGO 버스정류소정보. 공공데이터포털 키(DATA_GO_KR_API_KEY)를 실거래 API와 함께 쓴다. */
@ConfigurationProperties("dongne.tago")
public record TagoProperties(
        String baseUrl,
        String serviceKey,
        int pageSize,
        List<Duration> retryDelays,
        Duration connectTimeout,
        Duration readTimeout) {

    public TagoProperties {
        retryDelays = retryDelays == null ? List.of() : List.copyOf(retryDelays);
    }

    public boolean hasServiceKey() {
        return serviceKey != null && !serviceKey.isBlank();
    }
}
