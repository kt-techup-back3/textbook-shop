package com.stacktion.textbook.review.dto;

import com.stacktion.textbook.review.entity.Review;

import java.time.LocalDateTime;

public record PublicReviewResponse(
        Long reviewId,
        Long bookId,
        String authorName,
        int rating,
        String content,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public static PublicReviewResponse from(Review review) {

        return new PublicReviewResponse(
                review.getId(),
                review.getBook().getId(),
                maskName(review.getMember().getName()),
                review.getRating(),
                review.getContent(),
                review.getCreatedAt(),
                review.getUpdatedAt()
        );
    }

    // 공개 리뷰 작성자 이름 마스킹
    private static String maskName(String name) {

        if (name == null || name.isBlank()) {
            return "익명";
        }

        String value = name.strip();

        int length = value.codePointCount(0, value.length());

        if (length == 1) {
            return "*";
        }

        return value.substring(0, value.offsetByCodePoints(0, 1))
                + "*".repeat(length - 1);
    }
}