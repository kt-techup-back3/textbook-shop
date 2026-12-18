package com.stacktion.textbook.book.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.stacktion.textbook.book.dto.BookStockAddRequest;
import com.stacktion.textbook.book.dto.BookStockAddResponse;
import com.stacktion.textbook.book.dto.BookStockUpdateRequest;
import com.stacktion.textbook.book.service.AdminBookStockService;
import com.stacktion.textbook.global.response.ApiResponse;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "Admin Book Stock", description = "관리자 교재 재고 추가 및 수정 API")
@RestController
@RequestMapping("/api/admin/books")
@RequiredArgsConstructor
public class AdminBookStockController implements AdminBookStockApi {

    private final AdminBookStockService adminBookStockService;

    @Override
    @PatchMapping("/{bookId}/stock")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<BookStockAddResponse> addStock(
            @PathVariable("bookId") Long bookId,
            @Valid @RequestBody BookStockAddRequest request) {

        return ApiResponse.ok(
                adminBookStockService.addStock(bookId, request.addQuantity()),
                "재고가 추가되었습니다.");
    }

    @Override
    @PutMapping("/{bookId}/stock")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<BookStockAddResponse> updateStock(
            @PathVariable("bookId") Long bookId,
            @Valid @RequestBody BookStockUpdateRequest request) {

        return ApiResponse.ok(
                adminBookStockService.updateStock(bookId, request.stockQuantity()),
                "재고가 수정되었습니다.");
    }
}