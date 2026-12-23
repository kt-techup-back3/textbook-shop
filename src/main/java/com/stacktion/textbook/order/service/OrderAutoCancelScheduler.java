package com.stacktion.textbook.order.service;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 결제대기 자동 취소를 일정 간격(기본 1분)으로 실행해요.
 * 자동 테스트에서는 app.order.auto-cancel-enabled=false 로 꺼 두고, 필요한 테스트만 직접 불러요.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.order.auto-cancel-enabled", havingValue = "true", matchIfMissing = true)
public class OrderAutoCancelScheduler {

    private final OrderAutoCancelService orderAutoCancelService;

    // 앞 실행이 끝난 뒤부터 간격을 재요 (겹쳐서 실행되지 않음)
    @Scheduled(initialDelayString = "${app.order.auto-cancel-check-ms:60000}",
            fixedDelayString = "${app.order.auto-cancel-check-ms:60000}")
    public void run() {
        orderAutoCancelService.cancelExpiredOrders();
    }
}
