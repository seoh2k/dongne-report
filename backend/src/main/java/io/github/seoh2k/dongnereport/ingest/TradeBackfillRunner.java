package io.github.seoh2k.dongnereport.ingest;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * dongne.ingest.trade.backfill-on-startup=true로 실행하면 시작할 때 3년치를 한 번 받는다.
 * 외부에서 호출할 수 있는 관리용 API를 열지 않으려고 실행 옵션으로만 동작하게 했다.
 */
@Component
@Order(10)
@ConditionalOnProperty(name = "dongne.ingest.trade.backfill-on-startup", havingValue = "true")
public class TradeBackfillRunner implements ApplicationRunner {

    private final TradeIngestJob job;

    public TradeBackfillRunner(TradeIngestJob job) {
        this.job = job;
    }

    @Override
    public void run(ApplicationArguments args) {
        job.runBackfill();
    }
}
