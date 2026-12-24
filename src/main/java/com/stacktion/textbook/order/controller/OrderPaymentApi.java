package com.stacktion.textbook.order.controller;

import com.stacktion.textbook.global.config.LoginRequiredErrors;
import com.stacktion.textbook.global.config.SwaggerExamples;
import com.stacktion.textbook.global.response.ApiResponse;
import com.stacktion.textbook.order.dto.OrderCancelRequest;
import com.stacktion.textbook.order.dto.OrderResponse;
import com.stacktion.textbook.order.dto.PaymentInfoResponse;
import com.stacktion.textbook.order.dto.PaymentRequest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.http.ResponseEntity;

/**
 * 결제 · 주문 취소 · 결제 기록 조회 API의 Swagger 설명만 모아 둔 인터페이스입니다.
 * - 실제 동작은 OrderPaymentController 에 있어요.
 * - 401(로그인 필요)은 @LoginRequiredErrors 가 붙여 줘요.
 */
public interface OrderPaymentApi {

    String AMOUNT_REQUIRED = """
            {"success": false,
             "data": { "code" : "INVALID_INPUT"},
             "message": "amount: 결제 금액은 필수입니다."
            }
            """;

    String AMOUNT_NOT_POSITIVE = """
            {"success": false,
             "data": { "code" : "INVALID_INPUT"},
             "message": "amount: 결제 금액은 0보다 커야 합니다."
            }
            """;

    String REASON_TOO_LONG = """
            {"success": false,
             "data": { "code" : "INVALID_INPUT"},
             "message": "reason: 취소 사유는 200자 이하여야 합니다."
            }
            """;

    String PAYMENT_AMOUNT_MISMATCH = """
            {"success": false,
             "data": { "code" : "PAYMENT_AMOUNT_MISMATCH"},
             "message": "결제 금액이 주문 금액과 일치하지 않습니다."
            }
            """;

    String ORDER_NOT_FOUND = """
            {"success": false,
             "data": { "code" : "ORDER_NOT_FOUND"},
             "message": "주문을 찾을 수 없습니다."
            }
            """;

    String INVALID_ORDER_STATUS = """
            {"success": false,
             "data": { "code" : "INVALID_ORDER_STATUS"},
             "message": "현재 주문 상태에서는 처리할 수 없습니다."
            }
            """;

    @Operation(summary = "모의 결제", description = """
            결제 대기 상태의 주문만 결제할 수 있습니다.
            amount가 주문 총 금액과 같아야 결제가 성공합니다. 다르면 결제 실패 오류가 발생하고 주문은 결제 대기 상태로 남습니다.
            주문하고 15분 안에 결제하지 않으면 자동으로 취소되며, 취소된 주문을 결제하면 INVALID_ORDER_STATUS 입니다.
            결제가 완료되면 구매한 교재가 장바구니에서 삭제되고, 배송 상태는 '배송 대기'가 됩니다.
            """)
    @LoginRequiredErrors
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "결제 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "결제 금액 누락 또는 0 이하",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "금액 없음", value = AMOUNT_REQUIRED),
                                    @ExampleObject(name = "0원·음수", value = AMOUNT_NOT_POSITIVE)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "402", description = "결제 금액이 주문 금액과 다름",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "금액 불일치", value = PAYMENT_AMOUNT_MISMATCH)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "다른 회원의 주문",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "남의 주문", value = SwaggerExamples.FORBIDDEN)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "존재하지 않는 주문",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "없는 주문", value = ORDER_NOT_FOUND)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "결제 대기 상태가 아님, 동시 요청 충돌",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "처리할 수 없는 주문 상태", value = INVALID_ORDER_STATUS),
                                    @ExampleObject(name = "동시 요청 충돌", value = SwaggerExamples.CONCURRENT_UPDATE)
                            }))
    })
    ResponseEntity<ApiResponse<OrderResponse>> payOrder(Long memberId, Long orderId, PaymentRequest request);

    @Operation(summary = "주문 취소", description = """
            결제 대기와 결제 완료(배송 대기) 주문을 취소할 수 있습니다.
            배송 중이거나 배송 완료된 주문, 이미 취소된 주문은 취소할 수 없습니다.
            취소하면 차감했던 재고가 복구됩니다.
            결제 완료 주문을 취소하면 교재가 장바구니에 다시 담깁니다. (판매중이 아니거나 재고가 없는 교재는 제외)
            같은 순간에 장바구니 담기 등과 부딪히면 CONCURRENT_UPDATE 이며, 취소되지 않은 상태이므로 다시 시도하면 됩니다.
            body 의 reason 으로 취소 사유를 남길 수 있습니다. (생략 가능, 200자 이하)
            """)
    @LoginRequiredErrors
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "취소 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "취소 사유 200자 초과",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "사유가 너무 김", value = REASON_TOO_LONG)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "다른 회원의 주문",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "남의 주문", value = SwaggerExamples.FORBIDDEN)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "주문 또는 교재 없음",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "없는 주문", value = ORDER_NOT_FOUND),
                                    @ExampleObject(name = "없는 교재", value = SwaggerExamples.BOOK_NOT_FOUND)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "이미 취소됨·배송 중·배송 완료, 동시 요청 충돌",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "처리할 수 없는 주문 상태", value = INVALID_ORDER_STATUS),
                                    @ExampleObject(name = "동시 요청 충돌", value = SwaggerExamples.CONCURRENT_UPDATE)
                            }))
    })
    ResponseEntity<ApiResponse<OrderResponse>> cancelOrder(Long memberId, Long orderId, OrderCancelRequest request);

    @Operation(summary = "결제 기록 조회", description = """
            내 주문의 결제 금액, 환불 금액, 결제 시각, 배송 상태(배송 대기·배송 중·배송 완료)를 조회합니다.
            취소된 주문은 취소 사유(cancelReason)도 나옵니다. 자동 취소된 주문은 "결제 시간 초과로 자동 취소"입니다.
            결제 전 주문은 결제 금액 0원, 결제 후 취소된 주문은 환불 금액이 결제 금액과 같습니다.
            """)
    @LoginRequiredErrors
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "orderId 형식 오류",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "값 형식 오류", value = SwaggerExamples.INVALID_INPUT)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "다른 회원의 주문",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "남의 주문", value = SwaggerExamples.FORBIDDEN)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "존재하지 않는 주문",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "없는 주문", value = ORDER_NOT_FOUND)
                            }))
    })
    ResponseEntity<ApiResponse<PaymentInfoResponse>> getPaymentInfo(Long memberId, Long orderId);
}
