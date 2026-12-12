package com.stacktion.textbook.book.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record BookStockAddRequest(

        @Schema(description = "교재 수량 (1~100)", example = "5")
        @NotNull(message = "추가할 수량은 필수입니다.")
        @Min(value = 1, message = "수량은 최소 1개 이상이어야 합니다.")
        @Max(value = 100, message = "한 번에 추가할 수 있는 수량은 최대 100개 입니다.")
        Integer addQuantity

) {
}