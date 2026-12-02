package io.github.seoh2k.dongnereport.ingest;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param throttle           호출 사이 간격
 * @param ttl                단지 정보를 다시 받는 주기. 30일이면 단지마다 한 달에 한 번 갱신된다
 * @param maxComplexesPerRun 한 번 실행에서 정보를 받을 최대 단지 수. 단지 하나에 2번 호출하므로
 *                           공공데이터포털 하루 한도(개발 계정 1만 건) 안에 들도록 정한다
 */
@ConfigurationProperties("dongne.ingest.kapt")
public record KaptIngestProperties(Duration throttle, Duration ttl, int maxComplexesPerRun) {

    public KaptIngestProperties {
        throttle = throttle == null ? Duration.ZERO : throttle;
        ttl = ttl == null ? Duration.ofDays(30) : ttl;
    }
}
