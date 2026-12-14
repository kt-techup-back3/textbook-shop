package com.stacktion.textbook.review.dto;

import com.stacktion.textbook.review.entity.Review;

import java.time.LocalDateTime;

// 리뷰 응답 DTO
public record ReviewResponse(

        Long reviewId,
        Long bookId,
        int rating,
        String content,
        LocalDateTime createdAt,
        LocalDateTime updatedAt

) {

    // Review Entity를 응답 DTO로 변환
    public static ReviewResponse from(Review review) {

        return new ReviewResponse(
                review.getId(),
                review.getBook().getId(),
                review.getRating(),
                review.getContent(),
                review.getCreatedAt(),
                review.getUpdatedAt()
        );
    }
}