package io.github.seoh2k.dongnereport.ingest;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * dongne.ingest.location.refresh-on-startup=true로 실행하면 시작할 때 좌표를 한 번 변환한다.
 * 처음 좌표를 채울 때 쓴다. 실거래 3년치 수집(Order 10) 뒤에 실행해서 새 건물까지 변환한다.
 */
@Component
@Order(20)
@ConditionalOnProperty(name = "dongne.ingest.location.refresh-on-startup", havingValue = "true")
public class LocationRefreshRunner implements ApplicationRunner {

    private final LocationRefreshJob job;

    public LocationRefreshRunner(LocationRefreshJob job) {
        this.job = job;
    }

    @Override
    public void run(ApplicationArguments args) {
        job.run();
    }
}
