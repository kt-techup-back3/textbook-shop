package com.stacktion.textbook.order.dto;

import com.stacktion.textbook.order.entity.Order;
import java.time.LocalDateTime;
import java.util.List;

/** 주문 상세 조회 응답 */
public record OrderDetailResponse(
        Long orderId,
        String status,
        int totalPrice,
        LocalDateTime createdAt,
        List<Item> items
) {

    public record Item(
            Long orderItemId,
            Long bookId,
            String title,
            int quantity,
            int orderPrice
    ) {
    }

    public static OrderDetailResponse from(Order order) {
        List<Item> items = order.getOrderItems().stream()
                .map(item -> new Item(
                        item.getId(),
                        item.getBook().getId(),
                        item.getBook().getTitle(),
                        item.getQuantity(),
                        item.getOrderPrice()
                ))
                .toList();

        return new OrderDetailResponse(
                order.getId(),
                order.getStatus().name(),
                order.getTotalPrice(),
                order.getCreatedAt(),
                items
        );
    }
}