package com.stacktion.textbook.review.dto;

public record ReviewRatingResponse(
        Long bookId,
        Double averageRating,
        long reviewCount
) {
}