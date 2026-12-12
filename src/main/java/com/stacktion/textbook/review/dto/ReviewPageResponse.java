package com.stacktion.textbook.review.dto;

import java.util.List;

import org.springframework.data.domain.Page;

public record ReviewPageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {

    // Spring Data의 Page 객체를 페이징 응답 DTO로 변환
    public static <T> ReviewPageResponse<T> from(Page<T> reviewPage) {

        return new ReviewPageResponse<>(
                reviewPage.getContent(),
                reviewPage.getNumber(),
                reviewPage.getSize(),
                reviewPage.getTotalElements(),
                reviewPage.getTotalPages(),
                reviewPage.isFirst(),
                reviewPage.isLast()
        );
    }
}