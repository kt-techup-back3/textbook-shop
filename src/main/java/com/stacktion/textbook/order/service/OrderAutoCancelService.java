package com.stacktion.textbook.order.service;

import com.stacktion.textbook.order.entity.OrderStatus;
import com.stacktion.textbook.order.repository.OrderRepository;
import java.time.LocalDateTime;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 결제대기 주문 자동 취소
 *
 * 왜 필요할까?
 *   재고는 "주문할 때" 줄어들어요. 주문만 하고 결제하지 않으면 그 재고가 계속 묶여서
 *   다른 사람이 살 수 없어요. 그래서 정해진 시간(기본 15분)이 지나면 취소하고 재고를 되돌려요.
 *
 * 처리 순서
 *   (1) 시간이 지난 결제대기 주문 번호를 찾는다 (잠그지 않음)
 *   (2) 한 건씩 주문을 잠그고, 아직 결제대기인지 다시 확인한 뒤 취소한다
 *
 * 한 건씩 따로 처리(트랜잭션 분리)해서, 하나가 실패해도 나머지 주문은 계속 취소돼요.
 */
@Slf4j
@Service
public class OrderAutoCancelService {

    private final OrderRepository orderRepository;
    private final OrderPaymentService orderPaymentService;
    private final long limitMinutes;

    public OrderAutoCancelService(OrderRepository orderRepository,
                                  OrderPaymentService orderPaymentService,
                                  @Value("${app.order.auto-cancel-minutes:15}") long limitMinutes) {
        // 0 이하면 방금 만든 주문까지 바로 취소되므로 서버를 켤 때 막아요
        if (limitMinutes <= 0) {
            throw new IllegalArgumentException("app.order.auto-cancel-minutes 는 1 이상이어야 해요: " + limitMinutes);
        }
        this.orderRepository = orderRepository;
        this.orderPaymentService = orderPaymentService;
        this.limitMinutes = limitMinutes;
    }

    /** 결제 시간이 지난 주문을 모두 취소하고, 취소한 건수를 돌려줘요. */
    public int cancelExpiredOrders() {
        LocalDateTime deadline = LocalDateTime.now().minusMinutes(limitMinutes);
        List<Long> orderIds =
                orderRepository.findIdsByStatusCreatedBefore(OrderStatus.PENDING_PAYMENT, deadline);

        int cancelled = 0;
        for (Long orderId : orderIds) {
            try {
                if (orderPaymentService.cancelIfPaymentExpired(orderId, deadline)) {
                    cancelled++;
                }
            } catch (RuntimeException e) {
                // 이번에 실패한 주문은 다음 차례에 다시 시도해요
                log.warn("결제대기 자동 취소 실패: orderId={}", orderId, e);
            }
        }

        if (cancelled > 0) {
            log.info("결제대기 자동 취소: {}건 (기준 {}분)", cancelled, limitMinutes);
        }
        return cancelled;
    }
}
