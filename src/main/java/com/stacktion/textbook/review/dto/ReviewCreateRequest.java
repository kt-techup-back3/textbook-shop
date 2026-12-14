package com.stacktion.textbook.review.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ReviewCreateRequest(

        @NotNull(message = "주문 상품 ID는 필수입니다.")
        @Positive(message = "주문 상품 ID는 양수여야 합니다.")
        Long orderItemId,

        @NotNull(message = "별점은 필수입니다.")
        @Min(value = 1, message = "별점은 1점 이상이어야 합니다.")
        @Max(value = 5, message = "별점은 5점 이하여야 합니다.")
        Integer rating,

        @NotBlank(message = "리뷰 내용은 필수입니다.")
        @Size(max = 4000, message = "리뷰 내용은 4000자 이하여야 합니다.")
        String content

) {
}