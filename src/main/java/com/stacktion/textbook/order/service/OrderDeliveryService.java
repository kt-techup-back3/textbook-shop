package com.stacktion.textbook.order.service;

import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.order.dto.DeliveryStatusResponse;
import com.stacktion.textbook.order.entity.Order;
import com.stacktion.textbook.order.repository.OrderLockRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 배송 상태 변경 (관리자)
 *   결제 완료 → 배송 대기(READY) → 배송 중(SHIPPING) → 배송 완료(DELIVERED)
 *   배송 중부터는 주문을 취소할 수 없어요. (Order.markCancelled, OrderPaymentService.cancelOrder 에서 막음)
 *
 * 취소와 동시에 들어와도 꼬이지 않도록 결제·취소와 같은 주문 락(OrderLockRepository)을 잡고 바꿔요.
 */
@Service
@RequiredArgsConstructor
public class OrderDeliveryService {

    private final OrderLockRepository orderLockRepository;

    /** 배송 시작: 배송 대기 → 배송 중 */
    @Transactional
    public DeliveryStatusResponse startShipping(Long orderId) {
        Order order = findOrder(orderId);
        order.startShipping();
        return DeliveryStatusResponse.from(order);
    }

    /** 배송 완료: 배송 중 → 배송 완료 */
    @Transactional
    public DeliveryStatusResponse completeDelivery(Long orderId) {
        Order order = findOrder(orderId);
        order.completeDelivery();
        return DeliveryStatusResponse.from(order);
    }

    private Order findOrder(Long orderId) {
        return orderLockRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new CustomException(ErrorCode.ORDER_NOT_FOUND));
    }
}
