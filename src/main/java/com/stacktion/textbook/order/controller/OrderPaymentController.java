package com.stacktion.textbook.order.controller;

import com.stacktion.textbook.global.response.ApiResponse;
import com.stacktion.textbook.order.dto.OrderCancelRequest;
import com.stacktion.textbook.order.dto.OrderResponse;
import com.stacktion.textbook.order.dto.PaymentRequest;
import com.stacktion.textbook.order.service.OrderPaymentService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Payment", description = "결제 및 주문 취소 API")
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
    @Operation(
            summary = "모의 결제",
            description = """
                    결제 대기 상태의 주문만 결제할 수 있습니다.
                    amount가 주문 총 금액과 같아야 결제가 성공합니다. 다르면 결제 실패 오류가 발생하고 주문은 결제 대기 상태로 남습니다.
                    결제가 완료되면 구매한 교재가 장바구니에서 삭제됩니다.
                    """
    )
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
    @Operation(
            summary = "주문 취소",
            description = """
                    결제 대기와 결제 완료 주문 모두 취소할 수 있습니다.
                    취소하면 차감했던 재고가 복구됩니다.
                    결제 완료 주문을 취소하면 교재가 장바구니에 다시 담깁니다. (판매중이 아니거나 재고가 없는 교재는 제외)
                    body 의 reason 으로 취소 사유를 남길 수 있습니다. (생략 가능, 200자 이하)
                    이미 취소된 주문은 다시 취소할 수 없습니다.
                    """
    )
    @PostMapping("/{orderId}/cancel")
    public ResponseEntity<ApiResponse<OrderResponse>> cancelOrder(
            @AuthenticationPrincipal Long memberId,
            @PathVariable("orderId") Long orderId,
            @Valid @RequestBody(required = false) OrderCancelRequest request) {
        String reason = (request == null) ? null : request.reason();
        OrderResponse response = orderPaymentService.cancelOrder(memberId, orderId, reason);
        return ResponseEntity.ok(ApiResponse.ok(response, "주문이 취소되었습니다."));
    }
}
