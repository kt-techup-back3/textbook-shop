package com.stacktion.textbook.cart.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 장바구니 금액 요약
 *
 * - 구매 가능한 상품만 더한다 (품절·판매중지·재고부족 상품은 빠진다)
 * - 배송비는 무료 정책이라 따로 두지 않는다 → 결제 예정 금액 = 상품 합계
 */
@Getter
@AllArgsConstructor
public class CartSummaryResponse {

    @Schema(description = "계산에 들어간 상품 수 (구매 가능한 항목만)", example = "2")
    private int itemCount;

    @Schema(description = "상품 합계", example = "45000")
    private int totalProductPrice;

    @Schema(description = "결제 예정 금액 (배송비 무료라 상품 합계와 같음)", example = "45000")
    private int paymentPrice;

    public static CartSummaryResponse of(int itemCount, int totalProductPrice) {
        return new CartSummaryResponse(itemCount, totalProductPrice, totalProductPrice);
    }

    public static CartSummaryResponse empty() {
        return of(0, 0);
    }
}
