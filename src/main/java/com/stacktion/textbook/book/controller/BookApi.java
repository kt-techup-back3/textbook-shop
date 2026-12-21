
package com.stacktion.textbook.book.controller;

import com.stacktion.textbook.book.dto.BookDetailResponse;
import com.stacktion.textbook.book.dto.BookPageResponse;
import com.stacktion.textbook.global.response.ApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

public interface BookApi {

    @Operation(
            summary = "교재 목록 조회",
            description = """
                    교재 검색, 카테고리 필터, 정렬 및 페이징을 지원합니다.
                    판매 중지(INACTIVE) 교재는 조회 대상에서 제외됩니다.
                    동일한 정렬 값을 가진 교재는 ID 오름차순으로 추가 정렬됩니다.
                    """
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "교재 목록 조회 성공"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "잘못된 파라미터 타입, 페이징 범위 또는 정렬 조건",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(value = """
                                    {
                                      "success": false,
                                      "data": {
                                        "code": "INVALID_INPUT"
                                      },
                                      "message": "입력값이 올바르지 않습니다."
                                    }
                                    """)
                    )
            )
    })
    ApiResponse<BookPageResponse> getBooks(
            @Parameter(
                    description = """
                            검색 키워드입니다.
                            앞뒤 공백을 제거하며 빈 문자열은 검색 조건에서 제외합니다.
                            %, _, ! 문자는 검색 패턴이 아닌 일반 문자로 처리합니다.
                            """,
                    example = "Java"
            )
            String keyword,

            @Parameter(
                    description = """
                            교재 카테고리입니다.
                            앞뒤 공백을 제거하고 대문자로 정규화합니다.
                            빈 문자열은 필터 조건에서 제외합니다.
                            """,
                    example = "BACKEND"
            )
            String category,

            @Parameter(
                    description = "페이지 번호 (0부터 시작)",
                    schema = @Schema(
                            type = "integer",
                            minimum = "0",
                            defaultValue = "0"
                    )
            )
            int page,

            @Parameter(
                    description = "페이지당 교재 수 (1~100)",
                    schema = @Schema(
                            type = "integer",
                            minimum = "1",
                            maximum = "100",
                            defaultValue = "20"
                    )
            )
            int size,

            @Parameter(
                    description = """
                            정렬 조건 (필드,방향)
                            허용 필드: price, createdAt, title
                            허용 방향: asc, desc (대소문자 구분 없음)
                            기본값: createdAt,desc
                            """,
                    schema = @Schema(
                            type = "string",
                            defaultValue = "createdAt,desc"
                    ),
                    example = "price,asc"
            )
            String sort
    );

    @Operation(
            summary = "교재 상세 조회",
            description = """
                    교재 ID를 기준으로 상세 정보를 조회합니다.
                    존재하지 않거나 판매 중지(INACTIVE)된 교재는 조회할 수 없습니다.
                    """
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "교재 상세 조회 성공"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "잘못된 교재 ID 타입",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(value = """
                                    {
                                      "success": false,
                                      "data": {
                                        "code": "INVALID_INPUT"
                                      },
                                      "message": "입력값이 올바르지 않습니다."
                                    }
                                    """)
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "존재하지 않거나 판매 중지된 교재",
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
            )
    })
    ApiResponse<BookDetailResponse> getBook(
            @Parameter(
                    description = "조회할 교재의 ID",
                    required = true,
                    example = "1"
            )
            Long bookId
    );
}
