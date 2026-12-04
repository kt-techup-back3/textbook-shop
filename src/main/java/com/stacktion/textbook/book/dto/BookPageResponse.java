package com.stacktion.textbook.book.dto;

import java.util.List;

import org.springframework.data.domain.Page;

public record BookPageResponse(
        List<BookSummaryResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {

    // Spring Data의 Page 객체를 페이징 응답 DTO로 변환
    public static BookPageResponse from(
            Page<BookSummaryResponse> bookPage) {

        return new BookPageResponse(
                bookPage.getContent(),
                bookPage.getNumber(),
                bookPage.getSize(),
                bookPage.getTotalElements(),
                bookPage.getTotalPages(),
                bookPage.isFirst(),
                bookPage.isLast()
        );
    }
}