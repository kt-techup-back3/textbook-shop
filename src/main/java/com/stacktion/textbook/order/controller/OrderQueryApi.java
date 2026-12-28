package com.stacktion.textbook.order.controller;

import com.stacktion.textbook.global.config.LoginRequiredErrors;
import com.stacktion.textbook.global.config.SwaggerExamples;
import com.stacktion.textbook.global.response.ApiResponse;
import com.stacktion.textbook.order.dto.OrderDetailResponse;
import com.stacktion.textbook.order.dto.OrderPageResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

/**
 * 회원 주문 목록·상세 조회 API의 Swagger 설명만 모아 둔 인터페이스입니다.
 * - 실제 동작은 OrderQueryController 에 있어요.
 * - 본인 주문만 조회할 수 있고, 다른 회원의 주문은 403이에요.
 */
public interface OrderQueryApi {

    String ORDER_NOT_FOUND_EXAMPLE = """
            {
                "success": false,
                "data": {
                    "code": "ORDER_NOT_FOUND"
                },
                "message": "주문을 찾을 수 없습니다."
            }
            """;

    @Operation(
            summary = "본인 주문 목록 조회",
            description = """
                    로그인한 회원의 주문 목록을 최신 주문순으로 조회합니다.
                    동일한 주문일시의 경우 주문 ID 내림차순으로 정렬합니다.

                    주문 상태:
                    - PENDING_PAYMENT: 결제대기
                    - PAID: 결제완료
                    - CANCELLED: 주문취소

                    모든 주문 상태를 포함합니다.

                    페이징 조건:
                    - page: 0 이상
                    - size: 1~100
                    - page * size: 2,147,483,647 이하

                    유효한 페이징 조건에서 주문 내역이 없거나
                    조회 범위를 벗어난 페이지는 빈 목록을 반환합니다.

                    페이지 오프셋이 허용 범위를 초과하면
                    400 INVALID_INPUT을 반환합니다.
                    """
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "주문 목록 조회 성공",
                    content = @Content(
                            mediaType = "application/json",
                            examples = {
                                    @ExampleObject(
                                            name = "정상 조회",
                                            value = """
                                                    {
                                                        "success": true,
                                                        "data": {
                                                            "content": [
                                                                {
                                                                    "orderId": 1,
                                                                    "status": "PAID",
                                                                    "totalPrice": 64000,
                                                                    "createdAt": "2026-12-10T10:30:00"
                                                                }
                                                            ],
                                                            "page": 0,
                                                            "size": 10,
                                                            "totalElements": 1,
                                                            "totalPages": 1
                                                        },
                                                        "message": null
                                                    }
                                                    """
                                    ),
                                    @ExampleObject(
                                            name = "빈 주문 목록",
                                            value = """
                                                    {
                                                        "success": true,
                                                        "data": {
                                                            "content": [],
                                                            "page": 0,
                                                            "size": 10,
                                                            "totalElements": 0,
                                                            "totalPages": 0
                                                        },
                                                        "message": null
                                                    }
                                                    """
                                    )
                            }
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = """
                            잘못된 페이징 값 또는 타입,
                            페이지 오프셋 허용 범위 초과
                            (INVALID_INPUT)
                            """,
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = SwaggerExamples.INVALID_INPUT
                            )
                    )
            )
    })
    @LoginRequiredErrors
    ApiResponse<OrderPageResponse> getOrders(
            @Parameter(hidden = true)
            Long memberId,

            @Parameter(
                    description = """
                            페이지 번호 (0 이상).
                            page * size는 2,147,483,647 이하여야 합니다.
                            """,
                    example = "0",
                    schema = @Schema(
                            type = "integer",
                            format = "int32",
                            minimum = "0",
                            maximum = "2147483647",
                            defaultValue = "0"
                    )
            )
            int page,

            @Parameter(
                    description = "페이지 크기 (1~100)",
                    example = "10",
                    schema = @Schema(
                            type = "integer",
                            format = "int32",
                            minimum = "1",
                            maximum = "100",
                            defaultValue = "10"
                    )
            )
            int size
    );

    @Operation(
            summary = "본인 주문 상세 조회",
            description = """
                    로그인한 회원 본인의 주문 상세 정보를 조회합니다.

                    주문 상태:
                    - PENDING_PAYMENT: 결제대기
                    - PAID: 결제완료
                    - CANCELLED: 주문취소

                    orderPrice는 주문 당시 교재 1권의 단가입니다.
                    totalPrice는 주문 생성 시 저장된 총 주문 금액입니다.
                    교재명은 현재 등록된 교재명을 반환합니다.
                    판매 중지된 교재도 기존 주문 내역에서 조회할 수 있습니다.

                    다른 회원의 주문은 403,
                    존재하지 않는 주문은 404를 반환합니다.
                    관리자도 본인의 주문만 조회할 수 있습니다.
                    """
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "주문 상세 조회 성공",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "정상 조회",
                                    value = """
                                            {
                                                "success": true,
                                                "data": {
                                                    "orderId": 1,
                                                    "status": "PAID",
                                                    "totalPrice": 64000,
                                                    "createdAt": "2026-12-10T10:30:00",
                                                    "items": [
                                                        {
                                                            "bookId": 21,
                                                            "title": "Spring Boot 실전 입문",
                                                            "quantity": 2,
                                                            "orderPrice": 32000
                                                        }
                                                    ]
                                                },
                                                "message": null
                                            }
                                            """
                            )
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "잘못된 주문 ID 또는 타입 (INVALID_INPUT)",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = SwaggerExamples.INVALID_INPUT
                            )
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "403",
                    description = "다른 회원의 주문 (FORBIDDEN)",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = SwaggerExamples.FORBIDDEN
                            )
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "존재하지 않는 주문 (ORDER_NOT_FOUND)",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = ORDER_NOT_FOUND_EXAMPLE
                            )
                    )
            )
    })
    @LoginRequiredErrors
    ApiResponse<OrderDetailResponse> getOrder(
            @Parameter(hidden = true)
            Long memberId,

            @Parameter(
                    description = "주문 ID (양수)",
                    example = "1",
                    schema = @Schema(
                            type = "integer",
                            format = "int64",
                            minimum = "1"
                    )
            )
            Long orderId
    );

}
