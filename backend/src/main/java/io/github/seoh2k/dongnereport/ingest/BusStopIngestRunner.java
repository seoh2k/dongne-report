package io.github.seoh2k.dongnereport.ingest;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * dongne.ingest.bus-stop.ingest-on-startup=true로 실행하면 시작할 때 버스정류장을 한 번 받는다.
 * 단지 좌표가 있어야 하므로 좌표 갱신(Order 20) 뒤에 실행한다.
 */
@Component
@Order(30)
@ConditionalOnProperty(name = "dongne.ingest.bus-stop.ingest-on-startup", havingValue = "true")
public class BusStopIngestRunner implements ApplicationRunner {

    private final BusStopIngestJob job;

    public BusStopIngestRunner(BusStopIngestJob job) {
        this.job = job;
    }

    @Override
    public void run(ApplicationArguments args) {
        job.run();
    }
}
