package com.stacktion.textbook.book.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.stacktion.textbook.book.dto.BookStockAddRequest;
import com.stacktion.textbook.book.dto.BookStockAddResponse;
import com.stacktion.textbook.book.service.AdminBookStockService;
import com.stacktion.textbook.global.response.ApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "Admin Book Stock", description = "관리자 교재 재고 추가 API")
@RestController
@RequestMapping("/api/admin/books")
@RequiredArgsConstructor
public class AdminBookStockController {

    private final AdminBookStockService adminBookStockService;

    @Operation(
            summary = "관리자 교재 재고 추가",
            description = """
                    관리자 권한으로 교재 재고를 추가합니다. (1회 최대 100권)
                    품절 교재에 재고를 추가하면 자동으로 판매 중으로 바뀝니다.
                    """
    )
    @PatchMapping("/{bookId}/stock")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<BookStockAddResponse> addStock(
            @PathVariable("bookId") Long bookId,
            @Valid @RequestBody BookStockAddRequest request) {

        return ApiResponse.ok(
                adminBookStockService.addStock(bookId, request.addQuantity()),
                "재고가 추가되었습니다.");
    }
}