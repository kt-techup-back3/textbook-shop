
package com.stacktion.textbook.book.controller;

import com.stacktion.textbook.book.dto.BookDetailResponse;
import com.stacktion.textbook.book.dto.BookPageResponse;
import com.stacktion.textbook.book.service.BookService;
import com.stacktion.textbook.global.response.ApiResponse;

import io.swagger.v3.oas.annotations.tags.Tag;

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
public class BookController implements BookApi {

    private final BookService bookService;

    @Override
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

    @Override
    @GetMapping("/{bookId}")
    public ApiResponse<BookDetailResponse> getBook(
            @PathVariable("bookId") Long bookId
    ) {
        return ApiResponse.ok(bookService.getBook(bookId));
    }
}
