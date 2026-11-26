package io.github.seoh2k.dongnereport.ingest;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param throttle 호출 사이 간격. 공공데이터포털 호출 한도를 넉넉히 지키려고 둔다 */
@ConfigurationProperties("dongne.ingest.bus-stop")
public record BusStopIngestProperties(Duration throttle) {

    public BusStopIngestProperties {
        throttle = throttle == null ? Duration.ZERO : throttle;
    }
}
