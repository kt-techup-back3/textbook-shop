package com.stacktion.textbook.book.controller;

import com.stacktion.textbook.book.dto.BookDetailResponse;
import com.stacktion.textbook.book.dto.BookPageResponse;
import com.stacktion.textbook.book.service.BookService;
import com.stacktion.textbook.global.response.ApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Book", description = "교재 API")
@RestController
@RequestMapping("/api/books")
@RequiredArgsConstructor
public class BookController {

    private final BookService bookService;

    @Operation(
            summary = "교재 목록 조회",
            description = "교재 검색, 카테고리 필터, 정렬 및 페이징을 지원합니다."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "교재 목록 조회 성공"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "잘못된 검색, 페이징 또는 정렬 파라미터",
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
    @GetMapping
    public ApiResponse<BookPageResponse> getBooks(
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "category", required = false) String category,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            @RequestParam(name = "sort", defaultValue = "createdAt,desc") String sort
    ) {
        return ApiResponse.ok(
                bookService.getBooks(keyword, category, page, size, sort)
        );
    }

    @Operation(
            summary = "교재 상세 조회",
            description = "교재 ID를 기준으로 상세 정보를 조회합니다."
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
    @GetMapping("/{bookId}")
    public ApiResponse<BookDetailResponse> getBook(
            @PathVariable("bookId") Long bookId
    ) {
        return ApiResponse.ok(bookService.getBook(bookId));
    }
}