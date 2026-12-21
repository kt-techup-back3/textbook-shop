package com.stacktion.textbook.order.controller;

import com.stacktion.textbook.global.config.LoginRequiredErrors;
import com.stacktion.textbook.global.config.SwaggerExamples;
import com.stacktion.textbook.global.response.ApiResponse;
import com.stacktion.textbook.order.dto.OrderCreateRequest;
import com.stacktion.textbook.order.dto.OrderResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.http.ResponseEntity;

/**
 * 주문 API의 Swagger 설명만 모아 둔 인터페이스입니다.
 * - 실제 동작은 OrderController 에 있어요.
 * - 401(로그인 필요)은 @LoginRequiredErrors 가 붙여 줘요.
 */
public interface OrderApi {

    @Operation(
            summary = "주문 생성",
            description = """
                    로그인이 필요합니다. 주문하면 재고가 바로 차감되고, 주문은 결제 대기(PENDING_PAYMENT) 상태로 생성됩니다.
                    - 같은 교재를 여러 줄로 보내면 수량을 합쳐서 처리합니다.
                    - 교재당 최대 10권까지 주문할 수 있습니다. (여러 줄로 나눠도 합계로 검사)
                    - 재고는 비관적 락으로 차감해서, 주문이 동시에 몰려도 재고보다 많이 팔리지 않습니다.
                    - 다른 주문이 같은 교재를 처리 중이면 최대 3초까지 기다리고, 넘으면 409 CONCURRENT_UPDATE 로 실패합니다. (다시 시도하면 됩니다)
                    - 여러 교재 중 하나라도 실패하면 주문 전체가 취소되고 재고도 그대로입니다.
                    """
    )
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "201",
                description = "주문 생성 성공 (결제 대기)",
                content = @Content(
                        mediaType = "application/json",
                        examples = @ExampleObject(value = """
                                {
                                  "success": true,
                                  "data": {
                                    "orderId": 15,
                                    "status": "PENDING_PAYMENT",
                                    "totalPrice": 45000,
                                    "items": [
                                      { "bookId": 1, "title": "자바 프로그래밍 첫걸음", "quantity": 2, "orderPrice": 15000 },
                                      { "bookId": 3, "title": "C 언어 기초 다지기", "quantity": 1, "orderPrice": 15000 }
                                    ]
                                  },
                                  "message": "주문이 생성되었습니다."
                                }
                                """)
                )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "400",
                description = "잘못된 입력값 또는 수량 초과",
                content = @Content(
                        mediaType = "application/json",
                        examples = {
                                @ExampleObject(
                                        name = "주문할 교재 없음",
                                        value = """
                                                {
                                                  "success": false,
                                                  "data": {
                                                    "code": "INVALID_INPUT"
                                                  },
                                                  "message": "items: 주문할 교재를 1개 이상 담아주세요."
                                                }
                                                """
                                ),
                                @ExampleObject(
                                        name = "수량 1 미만",
                                        value = """
                                                {
                                                  "success": false,
                                                  "data": {
                                                    "code": "INVALID_INPUT"
                                                  },
                                                  "message": "items[0].quantity: 수량은 1개 이상이어야 합니다."
                                                }
                                                """
                                ),
                                @ExampleObject(
                                        name = "교재당 10권 초과",
                                        value = """
                                                {
                                                  "success": false,
                                                  "data": {
                                                    "code": "CART_QUANTITY_EXCEEDED"
                                                  },
                                                  "message": "교재당 최대 10권까지 담거나 주문할 수 있습니다."
                                                }
                                                """
                                )
                        }
                )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "404",
                description = "회원 또는 교재 없음",
                content = @Content(
                        mediaType = "application/json",
                        examples = {
                                @ExampleObject(
                                        name = "없는 교재",
                                        value = """
                                                {
                                                  "success": false,
                                                  "data": {
                                                    "code": "BOOK_NOT_FOUND"
                                                  },
                                                  "message": "교재를 찾을 수 없습니다."
                                                }
                                                """
                                ),
                                @ExampleObject(
                                        name = "없는 회원",
                                        value = """
                                                {
                                                  "success": false,
                                                  "data": {
                                                    "code": "MEMBER_NOT_FOUND"
                                                  },
                                                  "message": "회원을 찾을 수 없습니다."
                                                }
                                                """
                                )
                        }
                )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "409",
                description = "재고 부족, 판매 중이 아닌 교재, 동시 주문 충돌",
                content = @Content(
                        mediaType = "application/json",
                        examples = {
                                @ExampleObject(
                                        name = "재고 부족",
                                        value = """
                                                {
                                                  "success": false,
                                                  "data": {
                                                    "code": "OUT_OF_STOCK"
                                                  },
                                                  "message": "재고가 부족합니다."
                                                }
                                                """
                                ),
                                @ExampleObject(
                                        name = "판매 중이 아닌 교재",
                                        value = """
                                                {
                                                  "success": false,
                                                  "data": {
                                                    "code": "BOOK_NOT_ON_SALE"
                                                  },
                                                  "message": "판매 중인 교재가 아닙니다."
                                                }
                                                """
                                ),
                                @ExampleObject(
                                        name = "동시 주문 충돌 (락 대기 3초 초과)",
                                        value = SwaggerExamples.CONCURRENT_UPDATE
                                )
                        }
                )
        )
    })
    @LoginRequiredErrors
    ResponseEntity<ApiResponse<OrderResponse>> createOrder(Long memberId, OrderCreateRequest request);
}
