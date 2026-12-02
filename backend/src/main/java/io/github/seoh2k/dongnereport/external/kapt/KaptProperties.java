package io.github.seoh2k.dongnereport.external.kapt;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 국토교통부 공동주택 단지 목록제공 서비스와 기본 정보제공 서비스(K-apt).
 * 공공데이터포털 키(DATA_GO_KR_API_KEY)를 실거래 API와 함께 쓴다.
 *
 * @param baseUrl 두 서비스의 공통 앞부분. 서비스 이름과 기능 이름은 코드에 둔다
 */
@ConfigurationProperties("dongne.kapt")
public record KaptProperties(
        String baseUrl,
        String serviceKey,
        int pageSize,
        List<Duration> retryDelays,
        Duration connectTimeout,
        Duration readTimeout) {

    public KaptProperties {
        retryDelays = retryDelays == null ? List.of() : List.copyOf(retryDelays);
    }

    public boolean hasServiceKey() {
        return serviceKey != null && !serviceKey.isBlank();
    }
}
