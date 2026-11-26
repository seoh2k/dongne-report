package io.github.seoh2k.dongnereport.ingest;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** 매달 한 번 버스정류장을 다시 받는다. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "dongne.ingest.bus-stop.schedule-enabled", havingValue = "true", matchIfMissing = true)
public class BusStopIngestScheduler {

    private final BusStopIngestJob job;

    public BusStopIngestScheduler(BusStopIngestJob job) {
        this.job = job;
    }

    @Scheduled(cron = "${dongne.ingest.bus-stop.cron}", zone = "Asia/Seoul")
    public void ingestBusStops() {
        try {
            job.run();
        } catch (RuntimeException e) {
            // 실패는 실행 기록과 로그에 이미 남겼다. 다음 달에 다시 실행한다.
        }
    }
}
