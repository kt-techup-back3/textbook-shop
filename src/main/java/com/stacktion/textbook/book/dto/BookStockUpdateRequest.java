package com.stacktion.textbook.book.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record BookStockUpdateRequest (

        @Schema(description = "변경 후 재고 수량 (0 이상)", example = "5")
        @NotNull(message = "변경할 수량은 필수입니다.")
        @Min(value = 0, message = "재고는 음수가 될 수 없습니다.")
        Integer stockQuantity
){
}
