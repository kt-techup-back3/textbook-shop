package com.stacktion.textbook.book.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.stacktion.textbook.book.dto.BookCreateRequest;
import com.stacktion.textbook.book.dto.BookCreateResponse;
import com.stacktion.textbook.book.dto.BookStatusUpdateRequest;
import com.stacktion.textbook.book.dto.BookStatusUpdateResponse;
import com.stacktion.textbook.book.dto.BookUpdateRequest;
import com.stacktion.textbook.book.dto.BookUpdateResponse;
import com.stacktion.textbook.book.service.AdminBookService;
import com.stacktion.textbook.global.response.ApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "Admin Book", description = "관리자 교재 API")
@RestController
@RequestMapping("/api/admin/books")
@RequiredArgsConstructor
public class AdminBookController {
    private final AdminBookService adminBookService;
    @Operation(
            summary = "관리자 교재 등록",
            description = """
                    관리자 권한으로 신규 교재를 등록합니다.
                    ISBN과 이미지 URL은 선택 입력값입니다.
                    판매 상태를 생략하면 재고에 따라 자동으로 결정됩니다.
                    """
    )
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "201",
                    description = "교재 등록 성공",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(value = """
                                    {
                                      "success": true,
                                      "data": {
                                        "bookId": 21
                                      },
                                      "message": null
                                    }
                                    """)
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "잘못된 입력값 또는 재고와 판매 상태 불일치",
                    content = @Content(
                            mediaType = "application/json",
                            examples = {
                                    @ExampleObject(
                                            name = "입력값 검증 실패",
                                            value = """
                                                    {
                                                      "success": false,
                                                      "data": {
                                                        "code": "INVALID_INPUT"
                                                      },
                                                      "message": "price: 가격은 0 이상이어야 합니다."
                                                    }
                                                    """
                                    ),
                                    @ExampleObject(
                                            name = "재고와 판매 상태 불일치",
                                            value = """
                                                    {
                                                      "success": false,
                                                      "data": {
                                                        "code": "INVALID_STOCK_STATUS"
                                                      },
                                                      "message": "재고와 판매 상태가 일치하지 않습니다."
                                                    }
                                                    """
                                    )
                            }
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "로그인 필요",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(value = """
                                    {
                                      "success": false,
                                      "data": {
                                        "code": "UNAUTHORIZED"
                                      },
                                      "message": "로그인이 필요합니다."
                                    }
                                    """)
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "403",
                    description = "관리자 권한 필요",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(value = """
                                    {
                                      "success": false,
                                      "data": {
                                        "code": "FORBIDDEN"
                                      },
                                      "message": "접근 권한이 없습니다."
                                    }
                                    """)
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "409",
                    description = "ISBN 중복",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(value = """
                                    {
                                      "success": false,
                                      "data": {
                                        "code": "DUPLICATE_ISBN"
                                      },
                                      "message": "이미 등록된 ISBN입니다."
                                    }
                                    """)
                    )
            )
    })
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<BookCreateResponse> createBook(
            @Valid @RequestBody BookCreateRequest request) {
        return ApiResponse.ok(
                adminBookService.createBook(request)
        );
    }
    @Operation(
            summary = "관리자 교재 수정",
            description = """
                    관리자 권한으로 기존 교재의 기본 정보를 부분 수정합니다.
                    요청에 포함된 필드만 수정하며 생략된 필드는 기존 값을 유지합니다.
                    수정할 항목을 하나 이상 입력해야 합니다.
                    수정 가능 항목:
                    title, author, publisher, isbn, category,
                    description, price, imageUrl
                    출판사, ISBN, 설명, 이미지 URL은 null 또는 공백으로
                    입력하면 기존 값을 삭제할 수 있습니다.
                    교재명, 저자, 카테고리, 가격은 null을 허용하지 않습니다.
                    교재명, 저자, 카테고리는 공백도 허용하지 않습니다.
                    재고와 판매 상태는 별도 API의 관리 대상이며,
                    이 API에서는 수정할 수 없습니다.
                    판매 중지된 교재도 기본 정보 수정이 가능합니다.
                    """
    )
    @io.swagger.v3.oas.annotations.parameters.RequestBody(
            required = true,
            content = @Content(
                    mediaType = "application/json",
                    examples = {
                            @ExampleObject(
                                    name = "가격 부분 수정",
                                    value = """
                                            {
                                              "price": 30000
                                            }
                                            """
                            ),
                            @ExampleObject(
                                    name = "교재 기본 정보 수정",
                                    value = """
                                            {
                                              "title": "Spring Boot 실전 입문",
                                              "author": "김개발",
                                              "publisher": "한빛미디어",
                                              "isbn": "9781234567897",
                                              "category": "BACKEND",
                                              "description": "Spring Boot 실습 교재",
                                              "price": 32000,
                                              "imageUrl": "https://example.com/book.jpg"
                                            }
                                            """
                            ),
                            @ExampleObject(
                                    name = "선택 입력값 삭제",
                                    value = """
                                            {
                                              "publisher": null,
                                              "isbn": null,
                                              "description": null,
                                              "imageUrl": null
                                            }
                                            """
                            )
                    }
            )
    )
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "교재 수정 성공",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(value = """
                                    {
                                      "success": true,
                                      "data": {
                                        "bookId": 21
                                      },
                                      "message": null
                                    }
                                    """)
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "잘못된 입력값 또는 수정할 수 없는 필드",
                    content = @Content(
                            mediaType = "application/json",
                            examples = {
                                    @ExampleObject(
                                            name = "입력값 검증 실패",
                                            value = """
                                                    {
                                                      "success": false,
                                                      "data": {
                                                        "code": "INVALID_INPUT"
                                                      },
                                                      "message": "title: 교재명은 비워 둘 수 없습니다."
                                                    }
                                                    """
                                    ),
                                    @ExampleObject(
                                            name = "빈 요청 또는 잘못된 요청",
                                            value = """
                                                    {
                                                      "success": false,
                                                      "data": {
                                                        "code": "INVALID_INPUT"
                                                      },
                                                      "message": "입력값이 올바르지 않습니다."
                                                    }
                                                    """
                                    )
                            }
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "로그인 필요",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(value = """
                                    {
                                      "success": false,
                                      "data": {
                                        "code": "UNAUTHORIZED"
                                      },
                                      "message": "로그인이 필요합니다."
                                    }
                                    """)
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "403",
                    description = "관리자 권한 필요",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(value = """
                                    {
                                      "success": false,
                                      "data": {
                                        "code": "FORBIDDEN"
                                      },
                                      "message": "접근 권한이 없습니다."
                                    }
                                    """)
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "교재를 찾을 수 없음",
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
                    description = "ISBN 중복 또는 동시 수정 충돌",
                    content = @Content(
                            mediaType = "application/json",
                            examples = {
                            @ExampleObject(name = "ISBN 중복", value = """
                                    {
                                      "success": false,
                                      "data": {
                                        "code": "DUPLICATE_ISBN"
                                      },
                                      "message": "이미 등록된 ISBN입니다."
                                    }
                                    """),
                            @ExampleObject(name = "동시 수정 충돌", value = """
                                    {
                                      "success": false,
                                      "data": {
                                        "code": "CONCURRENT_UPDATE"
                                      },
                                      "message": "다른 요청과 동시에 수정되어 처리하지 못했습니다. 다시 시도해 주세요."
                                    }
                                    """)
                    }
                    )
            )
    })
    @PatchMapping("/{bookId}")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<BookUpdateResponse> updateBook(
            @PathVariable("bookId") Long bookId,
            @Valid @RequestBody BookUpdateRequest request) {
        return ApiResponse.ok(
                adminBookService.updateBook(bookId, request)
        );
    }

    @Operation(
            summary = "관리자 교재 판매 상태 변경",
            description = """
                    관리자 권한으로 교재의 판매 상태를 변경합니다.
                    INACTIVE는 판매 중지, ON_SALE은 판매 재개를 의미합니다.
                    판매 재개는 재고가 1권 이상일 때만 가능합니다.
                    재고가 0권이면 재고를 먼저 추가한 후 판매를 재개해야 합니다.
                    SOLD_OUT은 재고에 따라 자동으로 관리되므로 직접 지정할 수 없습니다.
                    동일한 상태로 반복 요청해도 성공하며 재고 수량은 변경하지 않습니다.
                    status 이외의 필드는 입력할 수 없습니다.
                    """
    )
    @io.swagger.v3.oas.annotations.parameters.RequestBody(
            required = true,
            content = @Content(
                    mediaType = "application/json",
                    examples = {
                            @ExampleObject(name = "판매 중지", value = """
                                    {"status": "INACTIVE"}
                                    """),
                            @ExampleObject(name = "판매 재개", value = """
                                    {"status": "ON_SALE"}
                                    """)
                    }
            )
    )
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "판매 상태 변경 성공",
                    content = @Content(
                            mediaType = "application/json",
                            examples = {
                                @ExampleObject(name = "판매 중지 성공", value = """
                                        {
                                          "success": true,
                                          "data": {
                                            "bookId": 21,
                                            "status": "INACTIVE"
                                          },
                                          "message": null
                                        }
                                        """),
                                @ExampleObject(name = "판매 재개 성공", value = """
                                        {
                                          "success": true,
                                          "data": {
                                            "bookId": 21,
                                            "status": "ON_SALE"
                                          },
                                          "message": null
                                        }
                                        """)
                            }
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "잘못된 입력값 또는 재고와 판매 상태 불일치",
                    content = @Content(
                            mediaType = "application/json",
                            examples = {
                                @ExampleObject(name = "필수 상태값 누락", value = """
                                        {
                                          "success": false,
                                          "data": {
                                            "code": "INVALID_INPUT"
                                          },
                                          "message": "status: 판매 상태는 필수입니다."
                                        }
                                        """),
                                @ExampleObject(name = "잘못된 상태값 또는 요청", value = """
                                        {
                                          "success": false,
                                          "data": {
                                            "code": "INVALID_INPUT"
                                          },
                                          "message": "입력값이 올바르지 않습니다."
                                        }
                                        """),
                                @ExampleObject(name = "재고와 판매 상태 불일치", value = """
                                        {
                                          "success": false,
                                          "data": {
                                            "code": "INVALID_STOCK_STATUS"
                                          },
                                          "message": "재고와 판매 상태가 일치하지 않습니다."
                                        }
                                        """)
                            }
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "로그인 필요",
                    content = @Content(
                            mediaType = "application/json",
                            examples = {
                                @ExampleObject(name = "미인증", value = """
                                        {
                                          "success": false,
                                          "data": {
                                            "code": "UNAUTHORIZED"
                                          },
                                          "message": "로그인이 필요합니다."
                                        }
                                        """)
                            }
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "403",
                    description = "관리자 권한 필요",
                    content = @Content(
                            mediaType = "application/json",
                            examples = {
                                @ExampleObject(name = "권한 없음", value = """
                                        {
                                          "success": false,
                                          "data": {
                                            "code": "FORBIDDEN"
                                          },
                                          "message": "접근 권한이 없습니다."
                                        }
                                        """)
                            }
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "교재를 찾을 수 없음",
                    content = @Content(
                            mediaType = "application/json",
                            examples = {
                                @ExampleObject(name = "교재 없음", value = """
                                        {
                                          "success": false,
                                          "data": {
                                            "code": "BOOK_NOT_FOUND"
                                          },
                                          "message": "교재를 찾을 수 없습니다."
                                        }
                                        """)
                            }
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "409",
                    description = "동시 수정 충돌",
                    content = @Content(
                            mediaType = "application/json",
                            examples = {
                                @ExampleObject(name = "동시 수정 충돌", value = """
                                        {
                                          "success": false,
                                          "data": {
                                            "code": "CONCURRENT_UPDATE"
                                          },
                                          "message": "다른 요청과 동시에 수정되어 처리하지 못했습니다. 다시 시도해 주세요."
                                        }
                                        """)
                            }
                    )
            )
    })
    @PatchMapping("/{bookId}/status")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<BookStatusUpdateResponse> updateBookStatus(
            @PathVariable("bookId") Long bookId,
            @Valid @RequestBody BookStatusUpdateRequest request) {

        return ApiResponse.ok(
                adminBookService.updateBookStatus(bookId, request)
        );
    }
}
