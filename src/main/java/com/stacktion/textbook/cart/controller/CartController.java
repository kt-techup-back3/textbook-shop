package com.stacktion.textbook.cart.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.stacktion.textbook.cart.dto.CartAddRequest;
import com.stacktion.textbook.cart.dto.CartItemResponse;
import com.stacktion.textbook.cart.dto.CartQuantityUpdateRequest;
import com.stacktion.textbook.cart.dto.CartResponse;
import com.stacktion.textbook.cart.dto.CartSummaryResponse;
import com.stacktion.textbook.cart.service.CartService;
import com.stacktion.textbook.global.response.ApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 장바구니 API
 *
 * - 모든 요청은 로그인이 필요하다 (JWT 토큰)
 * - @AuthenticationPrincipal Long memberId : 토큰에서 꺼낸 "로그인한 회원 ID"
 *
 *   POST   /api/cart-items                 담기
 *   GET    /api/cart-items                 조회
 *   GET    /api/cart-items/summary?cartItemIds=1,2  선택 항목 금액 요약
 *   PATCH  /api/cart-items/{cartItemId}    수량 변경
 *   DELETE /api/cart-items/{cartItemId}    1개 삭제
 *   DELETE /api/cart-items?cartItemIds=1,2 선택 삭제
 *   DELETE /api/cart-items/unavailable     품절 상품 삭제
 */
@Tag(name = "Cart", description = "장바구니 API")
@RestController
@RequestMapping("/api/cart-items")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    // 1. 장바구니 담기
    //    요청 예) { "bookId": 1, "quantity": 2 }
    //    응답 data : 담긴 장바구니 항목 ID
    @Operation(summary = "장바구니 담기")
    @PostMapping
    public ApiResponse<Long> addCartItem(
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody CartAddRequest request) {   // @Valid : DTO 의 @NotNull, @Min 검사 실행
        Long cartItemId = cartService.addCartItem(memberId, request);
        return ApiResponse.ok(cartItemId, "장바구니에 교재가 담겼습니다.");
    }

    // 2. 내 장바구니 조회
    @Operation(summary = "내 장바구니 조회")
    @GetMapping
    public ApiResponse<CartResponse> getCart(@AuthenticationPrincipal Long memberId) {
        CartResponse cart = cartService.getCart(memberId);
        return ApiResponse.ok(cart);
    }

    // 2-1. 선택한 항목의 금액 요약 (?cartItemIds=1,2)
    //    - 아무것도 안 보내면 0원
    @Operation(summary = "선택 항목 금액 요약",
            description = "체크한 장바구니 항목의 상품 합계와 결제 예정 금액을 계산합니다. "
                    + "구매할 수 없는 상품은 빠지고, 배송비는 무료입니다. (?cartItemIds=1,2)")
    @GetMapping("/summary")
    public ApiResponse<CartSummaryResponse> getCartSummary(
            @AuthenticationPrincipal Long memberId,
            @RequestParam(value = "cartItemIds", required = false) List<Long> cartItemIds) {
        return ApiResponse.ok(cartService.getCartSummary(memberId, cartItemIds));
    }

    // 3. 장바구니 수량 변경
    //    요청 예) PATCH /api/cart-items/5   { "quantity": 3 }
    @Operation(summary = "장바구니 수량 변경")
    @PatchMapping("/{cartItemId}")
    public ApiResponse<Void> updateQuantity(
            @AuthenticationPrincipal Long memberId,
            @PathVariable("cartItemId") Long cartItemId,    // URL 의 {cartItemId} 값을 꺼낸다
            @Valid @RequestBody CartQuantityUpdateRequest request) {
        cartService.updateItemQuantity(memberId, cartItemId, request.getQuantity());
        return ApiResponse.ok(null, "수량이 변경되었습니다.");
    }

    // 4-1. 장바구니 항목 1개 삭제
    //    요청 예) DELETE /api/cart-items/5
    @Operation(summary = "장바구니 항목 단건 삭제")
    @DeleteMapping("/{cartItemId}")
    public ApiResponse<Void> deleteCartItem(
            @AuthenticationPrincipal Long memberId,
            @PathVariable("cartItemId") Long cartItemId) {
        cartService.deleteCartItem(memberId, cartItemId);
        return ApiResponse.ok(null, "장바구니 항목이 삭제되었습니다.");
    }

    // 4-2. 선택한 항목 여러 개 삭제
    //    요청 예) DELETE /api/cart-items?cartItemIds=1,2,3
    @Operation(summary = "장바구니 항목 선택 삭제")
    @DeleteMapping
    public ApiResponse<Void> deleteCartItems(
            @AuthenticationPrincipal Long memberId,
            @RequestParam("cartItemIds") List<Long> cartItemIds) {   // ?cartItemIds=1,2,3 → [1, 2, 3]
        cartService.deleteCartItems(memberId, cartItemIds);
        return ApiResponse.ok(null, "선택한 항목들이 삭제되었습니다.");
    }

    // 4-3. 품절 / 판매종료 상품 한 번에 삭제
    @Operation(summary = "품절 / 판매종료 상품 일괄 삭제")
    @DeleteMapping("/unavailable")
    public ApiResponse<Void> deleteUnavailableItems(@AuthenticationPrincipal Long memberId) {
        cartService.deleteUnavailableItems(memberId);
        return ApiResponse.ok(null, "품절 및 판매 종료 상품이 삭제되었습니다.");
    }

    // 5. [장바구니 -> 결제 진행] 선택 상품 검증 및 체크아웃 데이터 조회 (?cartItemIds=1,2)
    @Operation(summary = "선택 상품 검증 및 체크아웃 데이터 조회",
            description = "결제 진행 전 호출합니다. (?cartItemIds=1,2)")
    @PostMapping("/checkout")
    public ApiResponse<List<CartItemResponse>> checkoutSelectedItems(
            @AuthenticationPrincipal Long memberId,
            @RequestParam("cartItemIds") List<Long> cartItemIds) {
        return ApiResponse.ok(cartService.prepareCheckout(memberId, cartItemIds));
    }

    // 6. [결제 완료 연동] 결제 완료된 교재 장바구니 비우기 (?bookIds=1,2)
    @Operation(summary = "결제 완료된 교재 장바구니 비우기",
            description = "결제 완료 후 호출합니다. (?bookIds=1,2)")
    @DeleteMapping("/payment-complete")
    public ApiResponse<Void> clearAfterPayment(
            @AuthenticationPrincipal Long memberId,
            @RequestParam("bookIds") List<Long> bookIds) {
        cartService.clearCartItemsAfterPayment(memberId, bookIds);
        return ApiResponse.ok(null, "결제 완료된 상품이 장바구니에서 비워졌습니다.");
    }
}
