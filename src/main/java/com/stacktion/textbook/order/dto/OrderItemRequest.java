package com.stacktion.textbook.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** 주문할 교재 한 줄: 어떤 교재를 몇 개 */
public record OrderItemRequest(

        @Schema(description = "교재 ID", example = "1")
        @NotNull(message = "교재 ID는 필수입니다.")
        Long bookId,

        @Schema(description = "교재 수량 (1 이상)", example = "1")
        @NotNull(message = "수량은 필수입니다.")
        @Min(value = 1, message = "수량은 1개 이상이어야 합니다.")
        Integer quantity
) {
}