package io.github.seoh2k.dongnereport.ingest;

import java.time.Duration;
import java.util.List;

import io.github.seoh2k.dongnereport.complex.RegionNames;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("dongne.ingest.trade")
public record TradeIngestProperties(
        List<String> regionCodes,
        int recentMonths,
        int backfillMonths,
        Duration throttle) {

    public TradeIngestProperties {
        regionCodes = regionCodes == null ? List.of() : List.copyOf(regionCodes);
        // 이름을 모르는 지역은 주소 앞에 시군구를 붙이지 못해 좌표 변환이 조용히 실패한다. 시작할 때 막는다.
        List<String> unknown = regionCodes.stream().filter(code -> RegionNames.of(code).isEmpty()).toList();
        if (!unknown.isEmpty()) {
            throw new IllegalArgumentException("RegionNames에 없는 수집 지역 코드: " + unknown);
        }
        throttle = throttle == null ? Duration.ZERO : throttle;
    }
}
