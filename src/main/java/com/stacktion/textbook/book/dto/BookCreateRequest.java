package com.stacktion.textbook.book.dto;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.validation.HttpUrl;
import com.stacktion.textbook.book.validation.Isbn13;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record BookCreateRequest(

        @NotBlank(message = "교재명은 필수입니다.")
        @Size(max = 200, message = "교재명은 200자 이하여야 합니다.")
        String title,

        @NotBlank(message = "저자는 필수입니다.")
        @Size(max = 100, message = "저자는 100자 이하여야 합니다.")
        String author,

        @Size(max = 100, message = "출판사는 100자 이하여야 합니다.")
        String publisher,

        @Isbn13
        String isbn,

        @NotBlank(message = "카테고리는 필수입니다.")
        @Size(max = 50, message = "카테고리는 50자 이하여야 합니다.")
        String category,

        @Size(max = 4000, message = "설명은 4000자 이하여야 합니다.")
        String description,

        @NotNull(message = "가격은 필수입니다.")
        @Min(value = 0, message = "가격은 0 이상이어야 합니다.")
        Integer price,

        @NotNull(message = "재고는 필수입니다.")
        @Min(value = 0, message = "재고는 0 이상이어야 합니다.")
        Integer stockQuantity,

        @HttpUrl
        @Size(max = 500, message = "이미지 URL은 500자 이하여야 합니다.")
        String imageUrl,

        Book.Status status

) {
}