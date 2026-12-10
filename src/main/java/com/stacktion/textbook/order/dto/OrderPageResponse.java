package com.stacktion.textbook.order.dto;

import com.stacktion.textbook.order.entity.Order;
import java.util.List;
import org.springframework.data.domain.Page;

/** 주문 목록 페이징 응답 */
public record OrderPageResponse(
        List<OrderSummaryResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {

    public static OrderPageResponse from(Page<Order> orders) {
        return new OrderPageResponse(
                orders.getContent().stream()
                        .map(OrderSummaryResponse::from)
                        .toList(),
                orders.getNumber(),
                orders.getSize(),
                orders.getTotalElements(),
                orders.getTotalPages()
        );
    }
}