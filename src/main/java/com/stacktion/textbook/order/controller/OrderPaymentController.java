package com.stacktion.textbook.order.controller;

import com.stacktion.textbook.global.response.ApiResponse;
import com.stacktion.textbook.order.dto.OrderCancelRequest;
import com.stacktion.textbook.order.dto.OrderResponse;
import com.stacktion.textbook.order.dto.PaymentInfoResponse;
import com.stacktion.textbook.order.dto.PaymentRequest;
import com.stacktion.textbook.order.service.OrderPaymentService;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 모의 결제 · 주문 취소 · 결제 기록 조회 API (로그인 필요)
 * Swagger 설명은 OrderPaymentApi 인터페이스에 있어요.
 * 주문 생성(POST /api/orders)은 OrderController 에 있어요.
 */
@Tag(name = "Payment", description = "결제 및 주문 취소 API")
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderPaymentController implements OrderPaymentApi {

    private final OrderPaymentService orderPaymentService;

    /**
     * 모의 결제
     * POST /api/orders/{orderId}/payment
     * 요청 예) { "amount": 45000 }
     */
    @Override
    @PostMapping("/{orderId}/payment")
    public ResponseEntity<ApiResponse<OrderResponse>> payOrder(
            @AuthenticationPrincipal Long memberId,
            @PathVariable("orderId") Long orderId,
            @Valid @RequestBody PaymentRequest request) {
        OrderResponse response = orderPaymentService.payOrder(memberId, orderId, request.amount());
        return ResponseEntity.ok(ApiResponse.ok(response, "결제가 완료되었습니다."));
    }

    /**
     * 주문 취소
     * POST /api/orders/{orderId}/cancel
     */
    @Override
    @PostMapping("/{orderId}/cancel")
    public ResponseEntity<ApiResponse<OrderResponse>> cancelOrder(
            @AuthenticationPrincipal Long memberId,
            @PathVariable("orderId") Long orderId,
            @Valid @RequestBody(required = false) OrderCancelRequest request) {
        String reason = (request == null) ? null : request.reason();
        OrderResponse response = orderPaymentService.cancelOrder(memberId, orderId, reason);
        return ResponseEntity.ok(ApiResponse.ok(response, "주문이 취소되었습니다."));
    }

    /**
     * 결제 기록 조회 (결제 금액 · 환불 금액 · 배송 상태)
     * GET /api/orders/{orderId}/payment
     */
    @Override
    @GetMapping("/{orderId}/payment")
    public ResponseEntity<ApiResponse<PaymentInfoResponse>> getPaymentInfo(
            @AuthenticationPrincipal Long memberId,
            @PathVariable("orderId") Long orderId) {
        PaymentInfoResponse response = orderPaymentService.getPaymentInfo(memberId, orderId);
        return ResponseEntity.ok(ApiResponse.ok(response, "결제 기록을 조회했습니다."));
    }
}
