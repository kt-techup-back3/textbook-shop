package com.stacktion.textbook.review.dto;

import com.stacktion.textbook.review.entity.Review;

import java.time.LocalDateTime;

public record MyReviewResponse(
        Long reviewId,
        Long bookId,
        String bookTitle,
        int rating,
        String content,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public static MyReviewResponse from(Review review) {

        return new MyReviewResponse(
                review.getId(),
                review.getBook().getId(),
                review.getBook().getTitle(),
                review.getRating(),
                review.getContent(),
                review.getCreatedAt(),
                review.getUpdatedAt()
        );
    }
}