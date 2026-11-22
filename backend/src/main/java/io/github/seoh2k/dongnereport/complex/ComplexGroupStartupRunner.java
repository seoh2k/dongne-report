package io.github.seoh2k.dongnereport.complex;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 서버를 시작할 때 모든 단지의 묶음을 다시 정한다.
 * 단지가 수백 곳이라 금방 끝나며, 이름 규칙이나 예외 표를 바꾼 뒤 재시작하면 바로 반영된다.
 * 3년치 수집(TradeBackfillRunner)보다 먼저 실행한다.
 */
@Component
@Order(0)
public class ComplexGroupStartupRunner implements ApplicationRunner {

    private final ComplexGroupService groupService;

    public ComplexGroupStartupRunner(ComplexGroupService groupService) {
        this.groupService = groupService;
    }

    @Override
    public void run(ApplicationArguments args) {
        groupService.regroupAll();
    }
}
