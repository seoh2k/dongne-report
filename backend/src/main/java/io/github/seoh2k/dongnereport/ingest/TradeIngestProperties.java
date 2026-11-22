package io.github.seoh2k.dongnereport.ingest;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("dongne.ingest.trade")
public record TradeIngestProperties(
        List<String> regionCodes,
        int recentMonths,
        int backfillMonths,
        Duration throttle) {

    public TradeIngestProperties {
        regionCodes = regionCodes == null ? List.of() : List.copyOf(regionCodes);
        throttle = throttle == null ? Duration.ZERO : throttle;
    }
}
