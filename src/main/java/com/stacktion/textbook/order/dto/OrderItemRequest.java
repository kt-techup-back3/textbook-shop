package com.stacktion.textbook.order.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** 주문할 교재 한 줄: 어떤 교재를 몇 개 */
public record OrderItemRequest(
        @NotNull(message = "교재 ID는 필수입니다.")
        Long bookId,

        @NotNull(message = "수량은 필수입니다.")
        @Min(value = 1, message = "수량은 1개 이상이어야 합니다.")
        Integer quantity
) {
}