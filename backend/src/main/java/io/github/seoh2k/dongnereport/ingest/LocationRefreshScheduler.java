package io.github.seoh2k.dongnereport.ingest;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** 매일 실거래 수집이 끝난 뒤, 새로 생긴 건물과 만료된 좌표를 변환한다. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "dongne.ingest.location.schedule-enabled", havingValue = "true", matchIfMissing = true)
public class LocationRefreshScheduler {

    private final LocationRefreshJob job;

    public LocationRefreshScheduler(LocationRefreshJob job) {
        this.job = job;
    }

    @Scheduled(cron = "${dongne.ingest.location.cron}", zone = "Asia/Seoul")
    public void refreshLocations() {
        try {
            job.run();
        } catch (RuntimeException e) {
            // 실패는 실행 기록과 로그에 이미 남겼다. 스케줄러는 다음 날 다시 실행한다.
        }
    }
}
