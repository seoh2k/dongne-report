package io.github.seoh2k.dongnereport.external.kakao;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("dongne.kakao")
public record KakaoProperties(
        String baseUrl,
        String restApiKey,
        List<Duration> retryDelays,
        Duration connectTimeout,
        Duration readTimeout) {

    public KakaoProperties {
        retryDelays = retryDelays == null ? List.of() : List.copyOf(retryDelays);
    }

    public boolean hasRestApiKey() {
        return restApiKey != null && !restApiKey.isBlank();
    }
}
