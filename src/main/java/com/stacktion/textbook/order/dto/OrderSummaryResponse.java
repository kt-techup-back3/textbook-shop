package com.stacktion.textbook.order.dto;

import com.stacktion.textbook.order.entity.Order;
import java.time.LocalDateTime;

/** 주문 목록 조회용 요약 응답 */
public record OrderSummaryResponse(
        Long orderId,
        String status,
        int totalPrice,
        LocalDateTime createdAt
) {

    public static OrderSummaryResponse from(Order order) {
        return new OrderSummaryResponse(
                order.getId(),
                order.getStatus().name(),
                order.getTotalPrice(),
                order.getCreatedAt()
        );
    }
}
