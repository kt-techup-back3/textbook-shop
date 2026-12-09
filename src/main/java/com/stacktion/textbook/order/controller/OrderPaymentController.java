package com.stacktion.textbook.order.controller;

import com.stacktion.textbook.global.response.ApiResponse;
import com.stacktion.textbook.order.dto.OrderResponse;
import com.stacktion.textbook.order.dto.PaymentRequest;
import com.stacktion.textbook.order.service.OrderPaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 모의 결제 · 주문 취소 API (로그인 필요)
 * 주문 생성(POST /api/orders)은 OrderController 에 있어요.
 */
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderPaymentController {

    private final OrderPaymentService orderPaymentService;

    /**
     * 모의 결제
     * POST /api/orders/{orderId}/payment
     * 요청 예) { "amount": 45000 }
     */
    @PostMapping("/{orderId}/payment")
    public ResponseEntity<ApiResponse<OrderResponse>> payOrder(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long orderId,
            @Valid @RequestBody PaymentRequest request) {
        OrderResponse response = orderPaymentService.payOrder(memberId, orderId, request.amount());
        return ResponseEntity.ok(ApiResponse.ok(response, "결제가 완료되었습니다."));
    }

    /**
     * 주문 취소
     * POST /api/orders/{orderId}/cancel
     */
    @PostMapping("/{orderId}/cancel")
    public ResponseEntity<ApiResponse<OrderResponse>> cancelOrder(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long orderId) {
        OrderResponse response = orderPaymentService.cancelOrder(memberId, orderId);
        return ResponseEntity.ok(ApiResponse.ok(response, "주문이 취소되었습니다."));
    }
}
