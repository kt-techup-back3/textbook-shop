package com.stacktion.textbook.book.dto;

import java.time.LocalDateTime;

import com.stacktion.textbook.book.entity.Book;

public record BookDetailResponse(
        Long bookId,
        String title,
        String author,
        String publisher,
        String isbn,
        String category,
        String description,
        int price,
        int stockQuantity,
        String imageUrl,
        Book.Status status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    // Book Entity를 상세 조회용 DTO로 변환
    public static BookDetailResponse from(Book book) {
        return new BookDetailResponse(
                book.getId(),
                book.getTitle(),
                book.getAuthor(),
                book.getPublisher(),
                book.getIsbn(),
                book.getCategory(),
                book.getDescription(),
                book.getPrice(),
                book.getStockQuantity(),
                book.getImageUrl(),
                book.getStatus(),
                book.getCreatedAt(),
                book.getUpdatedAt()
        );
    }
}