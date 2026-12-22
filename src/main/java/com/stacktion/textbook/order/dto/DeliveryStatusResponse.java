package com.stacktion.textbook.order.dto;

import com.stacktion.textbook.order.entity.DeliveryStatus;
import com.stacktion.textbook.order.entity.Order;
import com.stacktion.textbook.order.entity.OrderStatus;

import java.time.LocalDateTime;

/**
 * 배송 상태 변경 결과 (관리자 배송 API 응답)
 */
public record DeliveryStatusResponse(
        Long orderId,
        OrderStatus orderStatus,
        DeliveryStatus deliveryStatus,
        LocalDateTime paidAt
) {
    public static DeliveryStatusResponse from(Order order) {
        return new DeliveryStatusResponse(
                order.getId(),
                order.getStatus(),
                order.getDeliveryStatus(),
                order.getPaidAt()
        );
    }
}
