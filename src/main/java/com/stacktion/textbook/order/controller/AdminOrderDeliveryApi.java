package com.stacktion.textbook.order.controller;

import com.stacktion.textbook.global.config.AdminOnlyErrors;
import com.stacktion.textbook.global.config.SwaggerExamples;
import com.stacktion.textbook.global.response.ApiResponse;
import com.stacktion.textbook.order.dto.DeliveryStatusResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.http.ResponseEntity;

/**
 * 관리자 배송 상태 변경 API의 Swagger 설명만 모아 둔 인터페이스입니다.
 * - 실제 동작은 AdminOrderDeliveryController 에 있어요.
 * - 401(로그인 필요)·403(관리자 아님)은 @AdminOnlyErrors 가 붙여 줘요.
 */
public interface AdminOrderDeliveryApi {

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

    @Operation(summary = "배송 시작", description = """
            결제 완료 주문을 배송 대기 → 배송 중으로 바꿉니다.
            배송 중부터는 회원이 주문을 취소할 수 없습니다.
            """)
    @AdminOnlyErrors
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "배송 시작 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "orderId 형식 오류",
                    content = @Content(mediaType = "application/json",
                            examples = @ExampleObject(name = "값 형식 오류", value = SwaggerExamples.INVALID_INPUT))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "존재하지 않는 주문",
                    content = @Content(mediaType = "application/json",
                            examples = @ExampleObject(value = ORDER_NOT_FOUND))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "배송 대기 상태가 아님 (결제 전·취소·이미 배송 시작), 동시 요청 충돌",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "처리할 수 없는 주문 상태", value = INVALID_ORDER_STATUS),
                                    @ExampleObject(name = "동시 요청 충돌", value = SwaggerExamples.CONCURRENT_UPDATE)
                            }))
    })
    ResponseEntity<ApiResponse<DeliveryStatusResponse>> startShipping(Long orderId);

    @Operation(summary = "배송 완료", description = "배송 중인 주문을 배송 완료로 바꿉니다.")
    @AdminOnlyErrors
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "배송 완료 처리 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "orderId 형식 오류",
                    content = @Content(mediaType = "application/json",
                            examples = @ExampleObject(name = "값 형식 오류", value = SwaggerExamples.INVALID_INPUT))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "존재하지 않는 주문",
                    content = @Content(mediaType = "application/json",
                            examples = @ExampleObject(value = ORDER_NOT_FOUND))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "배송 중 상태가 아님, 동시 요청 충돌",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "처리할 수 없는 주문 상태", value = INVALID_ORDER_STATUS),
                                    @ExampleObject(name = "동시 요청 충돌", value = SwaggerExamples.CONCURRENT_UPDATE)
                            }))
    })
    ResponseEntity<ApiResponse<DeliveryStatusResponse>> completeDelivery(Long orderId);
}
