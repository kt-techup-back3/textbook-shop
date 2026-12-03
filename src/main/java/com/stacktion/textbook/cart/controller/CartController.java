package com.stacktion.textbook.cart.controller;

import com.stacktion.textbook.cart.dto.CartAddRequest;
import com.stacktion.textbook.cart.dto.CartQuantityUpdateRequest;
import com.stacktion.textbook.cart.dto.CartResponse;
import com.stacktion.textbook.cart.service.CartService;
import com.stacktion.textbook.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/cart-items")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    // 1. 장바구니 담기
    @PostMapping
    public ApiResponse<Long> addCartItem(@Valid @RequestBody CartAddRequest request) {
        Long cartItemId = cartService.addCartItem(request);
        return ApiResponse.ok(cartItemId, "장바구니에 교재가 담겼습니다.");
    }

    // 2. 내 장바구니 조회
    @GetMapping("/{memberId}")
    public ApiResponse<CartResponse> getCart(@PathVariable("memberId") Long memberId) {
        return ApiResponse.ok(cartService.getCart(memberId));
    }

    // 3. 장바구니 수량 변경
    @PatchMapping("/{cartItemId}")
    public ApiResponse<Void> updateQuantity(
            @PathVariable("cartItemId") Long cartItemId,
            @Valid @RequestBody CartQuantityUpdateRequest request) {
        cartService.updateItemQuantity(cartItemId, request.getQuantity());
        return ApiResponse.ok(null, "수량이 변경되었습니다.");
    }

    // 4-1. 장바구니 단건 삭제
    @DeleteMapping("/{cartItemId}")
    public ApiResponse<Void> deleteCartItem(@PathVariable("cartItemId") Long cartItemId) {
        cartService.deleteCartItem(cartItemId);
        return ApiResponse.ok(null, "장바구니 항목이 삭제되었습니다.");
    }

    // 4-2. 장바구니 선택 일괄 삭제 (?cartItemIds=1,2,3)
    @DeleteMapping
    public ApiResponse<Void> deleteCartItems(@RequestParam("cartItemIds") List<Long> cartItemIds) {
        cartService.deleteCartItems(cartItemIds);
        return ApiResponse.ok(null, "선택한 항목들이 삭제되었습니다.");
    }
}
