package io.github.seoh2k.dongnereport.ingest;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** 매일 새벽 최근 몇 달의 실거래를 다시 받는다. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "dongne.ingest.trade.schedule-enabled", havingValue = "true", matchIfMissing = true)
public class TradeIngestScheduler {

    private final TradeIngestJob job;

    public TradeIngestScheduler(TradeIngestJob job) {
        this.job = job;
    }

    @Scheduled(cron = "${dongne.ingest.trade.cron}", zone = "Asia/Seoul")
    public void ingestRecentTrades() {
        job.runRecent();
    }
}
