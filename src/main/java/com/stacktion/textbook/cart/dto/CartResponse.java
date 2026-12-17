package com.stacktion.textbook.cart.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;

@Getter
@AllArgsConstructor
public class CartResponse {
    private Long cartId;
    private List<CartItemResponse> items;
    private int totalCartPrice;          // 기존 필드 (구매 가능한 상품 합계) - 호환을 위해 유지
    private CartSummaryResponse summary; // 금액 요약 (장바구니 전체 중 구매 가능한 상품 기준)
}
