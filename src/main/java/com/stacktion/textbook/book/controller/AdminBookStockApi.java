package com.stacktion.textbook.book.controller;

import com.stacktion.textbook.book.dto.BookStockAddRequest;
import com.stacktion.textbook.book.dto.BookStockAddResponse;
import com.stacktion.textbook.book.dto.BookStockUpdateRequest;
import com.stacktion.textbook.global.config.AdminOnlyErrors;
import com.stacktion.textbook.global.config.SwaggerExamples;
import com.stacktion.textbook.global.response.ApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;

public interface AdminBookStockApi {

    @Operation(
            summary = "관리자 교재 재고 추가",
            description = """
                    관리자 권한으로 교재 재고를 추가합니다. (1회 최대 100권)
                    품절 교재에 재고를 추가하면 자동으로 판매 중으로 바뀝니다.
                    """
    )
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "200",
                description = "교재 재고 추가 성공",
                content = @Content(
                        mediaType = "application/json",
                        examples = @ExampleObject(value = """
                                {
                                  "success": true,
                                  "data": {
                                    "bookId": 21,
                                    "stockQuantity": 15,
                                    "status": "ON_SALE"
                                  },
                                  "message": "재고가 추가되었습니다."
                                }
                                """)
                )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "400",
                description = "잘못된 입력값",
                content = @Content(
                        mediaType = "application/json",
                        examples = {
                                @ExampleObject(
                                        name = "수량 누락",
                                        value = """
                                                {
                                                  "success": false,
                                                  "data": {
                                                    "code": "INVALID_INPUT"
                                                  },
                                                  "message": "addQuantity: 추가할 수량은 필수입니다."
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
                                                  "message": "addQuantity: 수량은 최소 1개 이상이어야 합니다."
                                                }
                                                """
                                ),
                                @ExampleObject(
                                        name = "수량 100 초과",
                                        value = """
                                                {
                                                  "success": false,
                                                  "data": {
                                                    "code": "INVALID_INPUT"
                                                  },
                                                  "message": "addQuantity: 한 번에 추가할 수 있는 수량은 최대 100개 입니다."
                                                }
                                                """
                                )
                        }
                )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "404",
                description = "존재하지 않는 교재",
                content = @Content(
                        mediaType = "application/json",
                        examples = @ExampleObject(value = """
                                {
                                  "success": false,
                                  "data": {
                                    "code": "BOOK_NOT_FOUND"
                                  },
                                  "message": "교재를 찾을 수 없습니다."
                                }
                                """)
                )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "409",
                description = "동시 추가 충돌",
                content = @Content(
                        mediaType = "application/json",
                        examples = @ExampleObject(value = SwaggerExamples.CONCURRENT_UPDATE)
                )
        )
    })
    @AdminOnlyErrors
    ApiResponse<BookStockAddResponse> addStock(Long bookId, BookStockAddRequest request);

    @Operation (
            summary = "관리자 교재 재고 수정",
            description = """
                    관리자 권한으로 교재 재고를 수정합니다.
                    음수는 넣을 수 없으며 0으로 바꾸면 자동으로 품절 교재로 바뀝니다.
                    품절 교재에 1 이상의 재고를 추가하면 판매 중으로 바뀝니다.
                    판매 중지 상품은 재고를 수정하여도 상태는 유지됩니다.
                    """
    )
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "200",
                description = "교재 재고 수정 성공",
                content = @Content(
                        mediaType = "application/json",
                        examples = @ExampleObject(value = """
                                {
                                  "success": true,
                                  "data": {
                                    "bookId": 21,
                                    "stockQuantity": 15,
                                    "status": "ON_SALE"
                                  },
                                  "message": "재고가 수정되었습니다."
                                }
                                """)
                )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "400",
                description = "잘못된 입력값",
                content = @Content(
                        mediaType = "application/json",
                        examples = {
                                @ExampleObject(
                                        name = "수량 누락",
                                        value = """
                                                {
                                                  "success": false,
                                                  "data": {
                                                    "code": "INVALID_INPUT"
                                                  },
                                                  "message": "stockQuantity: 변경할 수량은 필수입니다."
                                                }
                                                """
                                ),
                                @ExampleObject(
                                        name = "재고 음수 변경",
                                        value = """
                                                {
                                                  "success": false,
                                                  "data": {
                                                    "code": "INVALID_INPUT"
                                                  },
                                                  "message": "stockQuantity: 재고는 음수가 될 수 없습니다."
                                                }
                                                """
                                )
                        }
                )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "404",
                description = "존재하지 않는 교재",
                content = @Content(
                        mediaType = "application/json",
                        examples = @ExampleObject(value = """
                                {
                                  "success": false,
                                  "data": {
                                    "code": "BOOK_NOT_FOUND"
                                  },
                                  "message": "교재를 찾을 수 없습니다."
                                }
                                """)
                )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "409",
                description = "동시 수정 충돌",
                content = @Content(
                        mediaType = "application/json",
                        examples = @ExampleObject(value = SwaggerExamples.CONCURRENT_UPDATE)
                )
        )
    })
    @AdminOnlyErrors
    ApiResponse<BookStockAddResponse> updateStock(Long bookId, BookStockUpdateRequest request);

}
