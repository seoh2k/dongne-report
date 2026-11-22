package io.github.seoh2k.dongnereport.external.molit;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("dongne.molit")
public record MolitProperties(
        String baseUrl,
        String serviceKey,
        int pageSize,
        List<Duration> retryDelays,
        Duration connectTimeout,
        Duration readTimeout) {

    public MolitProperties {
        retryDelays = retryDelays == null ? List.of() : List.copyOf(retryDelays);
    }

    public boolean hasServiceKey() {
        return serviceKey != null && !serviceKey.isBlank();
    }
}
