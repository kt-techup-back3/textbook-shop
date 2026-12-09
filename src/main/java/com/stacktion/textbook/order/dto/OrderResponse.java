package com.stacktion.textbook.order.dto;

import com.stacktion.textbook.order.entity.Order;
import java.util.List;

/** 주문 결과 (주문번호, 상태, 총 금액, 주문한 교재 목록) */
public record OrderResponse(
        Long orderId,
        String status,
        int totalPrice,
        List<Item> items
) {

    public record Item(Long bookId, String title, int quantity, int orderPrice) {
    }

    public static OrderResponse from(Order order) {
        List<Item> items = order.getOrderItems().stream()
                .map(i -> new Item(
                        i.getBook().getId(),
                        i.getBook().getTitle(),
                        i.getQuantity(),
                        i.getOrderPrice()))
                .toList();
        return new OrderResponse(order.getId(), order.getStatus().name(), order.getTotalPrice(), items);
    }
}