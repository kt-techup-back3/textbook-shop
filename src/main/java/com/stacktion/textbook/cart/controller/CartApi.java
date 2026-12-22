package com.stacktion.textbook.cart.controller;

import java.util.List;

import com.stacktion.textbook.cart.dto.CartAddRequest;
import com.stacktion.textbook.cart.dto.CartItemResponse;
import com.stacktion.textbook.cart.dto.CartQuantityUpdateRequest;
import com.stacktion.textbook.cart.dto.CartResponse;
import com.stacktion.textbook.cart.dto.CartSummaryResponse;
import com.stacktion.textbook.global.config.LoginRequiredErrors;
import com.stacktion.textbook.global.config.SwaggerExamples;
import com.stacktion.textbook.global.response.ApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;

/**
 * 장바구니 API의 Swagger 설명만 모아 둔 인터페이스입니다.
 * - 실제 동작은 CartController 에 있어요.
 * - 401(로그인 필요)은 @LoginRequiredErrors 가 붙여 줘요.
 * - 여러 영역에서 쓰는 오류 예시는 SwaggerExamples, 장바구니에서만 쓰는 예시는 여기에 둬요.
 */
public interface CartApi {

    String BOOK_ID_REQUIRED = """
            {"success": false,
             "data": { "code" : "INVALID_INPUT"},
             "message": "bookId: 교재 ID는 필수입니다."
            }
            """;

    String QUANTITY_TOO_SMALL = """
            {"success": false,
             "data": { "code" : "INVALID_INPUT"},
             "message": "quantity: 수량은 최소 1개 이상이어야 합니다."
            }
            """;

    String QUANTITY_TOO_LARGE = """
            {"success": false,
             "data": { "code" : "INVALID_INPUT"},
             "message": "quantity: 장바구니에는 교재당 최대 10권까지 담을 수 있습니다."
            }
            """;

    String CART_QUANTITY_EXCEEDED = """
            {"success": false,
             "data": { "code" : "CART_QUANTITY_EXCEEDED"},
             "message": "교재당 최대 10권까지 담거나 주문할 수 있습니다."
            }
            """;

    String MEMBER_NOT_FOUND = """
            {"success": false,
             "data": { "code" : "MEMBER_NOT_FOUND"},
             "message": "회원을 찾을 수 없습니다."
            }
            """;

    String CART_ITEM_NOT_FOUND = """
            {"success": false,
             "data": { "code" : "CART_ITEM_NOT_FOUND"},
             "message": "장바구니 상품을 찾을 수 없습니다."
            }
            """;

    String BOOK_NOT_ON_SALE = """
            {"success": false,
             "data": { "code" : "BOOK_NOT_ON_SALE"},
             "message": "판매 중인 교재가 아닙니다."
            }
            """;

    String OUT_OF_STOCK = """
            {"success": false,
             "data": { "code" : "OUT_OF_STOCK"},
             "message": "재고가 부족합니다."
            }
            """;

    @Operation(summary = "장바구니 담기", description = """
            이미 담긴 교재면 수량을 더합니다. 교재당 최대 10권까지 담을 수 있습니다.
            - 한 번에 10권을 넘게 보내면 INVALID_INPUT, 이미 담긴 수량과 합쳐 10권을 넘으면 CART_QUANTITY_EXCEEDED 입니다.
            - 같은 교재를 동시에 처음 담으면 하나만 저장되고 나머지는 409 CONCURRENT_UPDATE 입니다. (다시 시도하면 됩니다)
            """)
    @LoginRequiredErrors
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "담기 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "잘못된 입력값 또는 교재당 10권 초과",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "교재 ID 없음", value = BOOK_ID_REQUIRED),
                                    @ExampleObject(name = "수량 1 미만", value = QUANTITY_TOO_SMALL),
                                    @ExampleObject(name = "한 번에 10권 초과", value = QUANTITY_TOO_LARGE),
                                    @ExampleObject(name = "담긴 수량과 합쳐 10권 초과", value = CART_QUANTITY_EXCEEDED)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "회원 또는 교재 없음",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "없는 교재", value = SwaggerExamples.BOOK_NOT_FOUND),
                                    @ExampleObject(name = "없는 회원", value = MEMBER_NOT_FOUND)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "판매 중이 아닌 교재, 재고 부족, 동시 담기 충돌",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "판매 중이 아닌 교재", value = BOOK_NOT_ON_SALE),
                                    @ExampleObject(name = "재고 부족", value = OUT_OF_STOCK),
                                    @ExampleObject(name = "동시 담기 충돌", value = SwaggerExamples.CONCURRENT_UPDATE)
                            }))
    })
    ApiResponse<Long> addCartItem(Long memberId, CartAddRequest request);

    @Operation(summary = "내 장바구니 조회", description = "총 금액에는 구매할 수 있는 상품만 더합니다.")
    @LoginRequiredErrors
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공")
    })
    ApiResponse<CartResponse> getCart(Long memberId);

    @Operation(summary = "선택 항목 금액 요약",
            description = "체크한 장바구니 항목의 상품 합계와 결제 예정 금액을 계산합니다. "
                    + "구매할 수 없는 상품은 빠지고, 배송비는 무료입니다. 아무것도 보내지 않으면 0원입니다. (?cartItemIds=1,2)")
    @LoginRequiredErrors
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "계산 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "cartItemIds 형식 오류",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "잘못된 cartItemIds", value = SwaggerExamples.INVALID_INPUT)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "다른 회원의 장바구니 항목",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "남의 항목", value = SwaggerExamples.FORBIDDEN)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "없는 장바구니 항목",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "없는 항목", value = CART_ITEM_NOT_FOUND)
                            }))
    })
    ApiResponse<CartSummaryResponse> getCartSummary(Long memberId, List<Long> cartItemIds);

    @Operation(summary = "장바구니 수량 변경", description = "수량은 1 ~ 10권까지 바꿀 수 있습니다.")
    @LoginRequiredErrors
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "변경 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "잘못된 입력값",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "수량 1 미만", value = QUANTITY_TOO_SMALL),
                                    @ExampleObject(name = "한 번에 10권 초과", value = QUANTITY_TOO_LARGE),
                                    @ExampleObject(name = "값 형식 오류", value = SwaggerExamples.INVALID_INPUT)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "다른 회원의 장바구니 항목",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "남의 항목", value = SwaggerExamples.FORBIDDEN)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "없는 장바구니 항목",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "없는 항목", value = CART_ITEM_NOT_FOUND)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "판매 중이 아닌 교재, 재고 부족",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "판매 중이 아닌 교재", value = BOOK_NOT_ON_SALE),
                                    @ExampleObject(name = "재고 부족", value = OUT_OF_STOCK)
                            }))
    })
    ApiResponse<Void> updateQuantity(Long memberId, Long cartItemId, CartQuantityUpdateRequest request);

    @Operation(summary = "장바구니 항목 단건 삭제")
    @LoginRequiredErrors
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "삭제 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "cartItemId 형식 오류",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "값 형식 오류", value = SwaggerExamples.INVALID_INPUT)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "다른 회원의 장바구니 항목",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "남의 항목", value = SwaggerExamples.FORBIDDEN)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "없는 장바구니 항목",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "없는 항목", value = CART_ITEM_NOT_FOUND)
                            }))
    })
    ApiResponse<Void> deleteCartItem(Long memberId, Long cartItemId);

    @Operation(summary = "장바구니 항목 선택 삭제", description = "(?cartItemIds=1,2,3)")
    @LoginRequiredErrors
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "삭제 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "cartItemIds 누락 또는 형식 오류",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "잘못된 cartItemIds", value = SwaggerExamples.INVALID_INPUT)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "다른 회원의 장바구니 항목",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "남의 항목", value = SwaggerExamples.FORBIDDEN)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "없는 장바구니 항목",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "없는 항목", value = CART_ITEM_NOT_FOUND)
                            }))
    })
    ApiResponse<Void> deleteCartItems(Long memberId, List<Long> cartItemIds);

    @Operation(summary = "품절 / 판매종료 상품 일괄 삭제")
    @LoginRequiredErrors
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "삭제 성공")
    })
    ApiResponse<Void> deleteUnavailableItems(Long memberId);

    @Operation(summary = "선택 상품 검증 및 체크아웃 데이터 조회",
            description = "결제 진행 전 호출합니다. (?cartItemIds=1,2)")
    @LoginRequiredErrors
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "검증 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "cartItemIds 누락 또는 형식 오류",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "잘못된 cartItemIds", value = SwaggerExamples.INVALID_INPUT)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "다른 회원의 장바구니 항목",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "남의 항목", value = SwaggerExamples.FORBIDDEN)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "없는 장바구니 항목",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "없는 항목", value = CART_ITEM_NOT_FOUND)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "판매 중이 아닌 교재, 재고 부족",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "판매 중이 아닌 교재", value = BOOK_NOT_ON_SALE),
                                    @ExampleObject(name = "재고 부족", value = OUT_OF_STOCK)
                            }))
    })
    ApiResponse<List<CartItemResponse>> checkoutSelectedItems(Long memberId, List<Long> cartItemIds);

    @Operation(summary = "결제 완료된 교재 장바구니 비우기",
            description = "결제 완료 후 호출합니다. (?bookIds=1,2)")
    @LoginRequiredErrors
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "삭제 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "bookIds 누락 또는 형식 오류",
                    content = @Content(mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "잘못된 bookIds", value = SwaggerExamples.INVALID_INPUT)
                            }))
    })
    ApiResponse<Void> clearAfterPayment(Long memberId, List<Long> bookIds);
}
