package com.stacktion.textbook.cart.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class CartQuantityUpdateRequest {

    @Schema(description = "교재 수량 (1 ~ 10)", example = "2")
    @Min(value = 1, message = "수량은 최소 1개 이상이어야 합니다.")
    @Max(value = 10, message = "장바구니에는 교재당 최대 10권까지 담을 수 있습니다.")
    private int quantity;
}
