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

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "Admin Book", description = "관리자 교재 API")
@RestController
@RequestMapping("/api/admin/books")
@RequiredArgsConstructor
public class AdminBookController implements AdminBookApi {
    private final AdminBookService adminBookService;

    @Override
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<BookCreateResponse> createBook(
            @Valid @RequestBody BookCreateRequest request) {
        return ApiResponse.ok(
                adminBookService.createBook(request)
        );
    }

    @Override
    @PatchMapping("/{bookId}")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<BookUpdateResponse> updateBook(
            @PathVariable("bookId") Long bookId,
            @Valid @RequestBody BookUpdateRequest request) {
        return ApiResponse.ok(
                adminBookService.updateBook(bookId, request)
        );
    }

    @Override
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
