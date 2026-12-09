package com.stacktion.textbook.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

/**
 * 주문 생성 요청
 * 예) { "items": [ { "bookId": 1, "quantity": 2 }, { "bookId": 3, "quantity": 1 } ] }
 */
public record OrderCreateRequest(
        @NotEmpty(message = "주문할 교재를 1개 이상 담아주세요.")
        @Valid
        List<OrderItemRequest> items
) {
}