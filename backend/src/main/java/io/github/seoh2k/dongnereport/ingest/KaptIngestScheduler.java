package io.github.seoh2k.dongnereport.ingest;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * 매일 실행하지만, 단지마다 정보를 받은 지 ttl(30일)이 지난 것만 다시 받으므로 단지 기준으로는 월 1회 갱신이다.
 * 처음 채울 때는 하루 한도 안에서 며칠에 나눠 받는다.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "dongne.ingest.kapt.schedule-enabled", havingValue = "true", matchIfMissing = true)
public class KaptIngestScheduler {

    private final KaptIngestJob job;

    public KaptIngestScheduler(KaptIngestJob job) {
        this.job = job;
    }

    @Scheduled(cron = "${dongne.ingest.kapt.cron}", zone = "Asia/Seoul")
    public void ingestKapt() {
        try {
            job.run();
        } catch (RuntimeException e) {
            // 실패는 실행 기록과 로그에 이미 남겼다. 다음 날 다시 실행한다.
        }
    }
}
