package com.stacktion.textbook.cart.controller;

import com.stacktion.textbook.cart.dto.CartAddRequest;
import com.stacktion.textbook.cart.dto.CartItemResponse;
import com.stacktion.textbook.cart.dto.CartQuantityUpdateRequest;
import com.stacktion.textbook.cart.dto.CartResponse;
import com.stacktion.textbook.cart.service.CartService;
import com.stacktion.textbook.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/cart-items")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    // 1. 장바구니 담기
    @PostMapping
    public ApiResponse<Long> addCartItem(
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody CartAddRequest request) {
        Long cartItemId = cartService.addCartItem(memberId, request);
        return ApiResponse.ok(cartItemId, "장바구니에 교재가 담겼습니다.");
    }

    // 2. 내 장바구니 조회
    @GetMapping
    public ApiResponse<CartResponse> getCart(@AuthenticationPrincipal Long memberId) {
        return ApiResponse.ok(cartService.getCart(memberId));
    }

    // 3. 장바구니 수량 변경
    @PatchMapping("/{cartItemId}")
    public ApiResponse<Void> updateQuantity(
            @AuthenticationPrincipal Long memberId,
            @PathVariable("cartItemId") Long cartItemId,
            @Valid @RequestBody CartQuantityUpdateRequest request) {
        cartService.updateItemQuantity(memberId, cartItemId, request.getQuantity());
        return ApiResponse.ok(null, "수량이 변경되었습니다.");
    }

    // 4-1. 장바구니 단건 삭제
    @DeleteMapping("/{cartItemId}")
    public ApiResponse<Void> deleteCartItem(
            @AuthenticationPrincipal Long memberId,
            @PathVariable("cartItemId") Long cartItemId) {
        cartService.deleteCartItem(memberId, cartItemId);
        return ApiResponse.ok(null, "장바구니 항목이 삭제되었습니다.");
    }

    // 4-2. 장바구니 선택 일괄 삭제 (?cartItemIds=1,2,3)
    @DeleteMapping
    public ApiResponse<Void> deleteCartItems(
            @AuthenticationPrincipal Long memberId,
            @RequestParam("cartItemIds") List<Long> cartItemIds) {
        cartService.deleteCartItems(memberId, cartItemIds);
        return ApiResponse.ok(null, "선택한 항목들이 삭제되었습니다.");
    }

    // 4-3. 품절/판매종료 상품 전체 삭제
    @DeleteMapping("/unavailable")
    public ApiResponse<Void> deleteUnavailableItems(@AuthenticationPrincipal Long memberId) {
        cartService.deleteUnavailableItems(memberId);
        return ApiResponse.ok(null, "품절 및 판매 종료 상품이 삭제되었습니다.");
    }

    // 5. [장바구니 -> 결제 진행] 선택 상품 검증 및 체크아웃 데이터 조회 (?cartItemIds=1,2)
    @PostMapping("/checkout")
    public ApiResponse<List<CartItemResponse>> checkoutSelectedItems(
            @AuthenticationPrincipal Long memberId,
            @RequestParam("cartItemIds") List<Long> cartItemIds) {
        return ApiResponse.ok(cartService.prepareCheckout(memberId, cartItemIds));
    }

    // 6. [결제 완료 연동] 결제 완료된 교재 장바구니 비우기 (?bookIds=1,2)
    @DeleteMapping("/payment-complete")
    public ApiResponse<Void> clearAfterPayment(
            @AuthenticationPrincipal Long memberId,
            @RequestParam("bookIds") List<Long> bookIds) {
        cartService.clearCartItemsAfterPayment(memberId, bookIds);
        return ApiResponse.ok(null, "결제 완료된 상품이 장바구니에서 비워졌습니다.");
    }

    // 7. [결제 취소 연동] 주문 취소 시 장바구니 복원
    @PostMapping("/payment-cancel")
    public ApiResponse<Void> restoreAfterCancel(
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody List<CartAddRequest> restoreRequests) {
        cartService.restoreCartItemsAfterCancel(memberId, restoreRequests);
        return ApiResponse.ok(null, "취소된 주문 상품이 장바구니에 복원되었습니다.");
    }
}
