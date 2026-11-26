package io.github.seoh2k.dongnereport.ingest;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param ttl       좌표를 다시 변환하기까지의 기간(결정 003의 갱신형 캐시)
 * @param throttle  호출 사이 간격. 카카오 호출 한도를 넉넉히 지키려고 둔다
 */
@ConfigurationProperties("dongne.ingest.location")
public record LocationRefreshProperties(Duration ttl, Duration throttle) {

    public LocationRefreshProperties {
        ttl = ttl == null ? Duration.ofDays(30) : ttl;
        throttle = throttle == null ? Duration.ZERO : throttle;
    }
}
