package io.github.seoh2k.dongnereport.ingest;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * dongne.ingest.kapt.ingest-on-startup=true로 실행하면 시작할 때 단지 정보를 한 번 받는다.
 * 실거래 단지가 있어야 연결되므로 실거래 수집(Order 10) 뒤에 실행한다.
 */
@Component
@Order(15)
@ConditionalOnProperty(name = "dongne.ingest.kapt.ingest-on-startup", havingValue = "true")
public class KaptIngestRunner implements ApplicationRunner {

    private final KaptIngestJob job;

    public KaptIngestRunner(KaptIngestJob job) {
        this.job = job;
    }

    @Override
    public void run(ApplicationArguments args) {
        job.run();
    }
}
