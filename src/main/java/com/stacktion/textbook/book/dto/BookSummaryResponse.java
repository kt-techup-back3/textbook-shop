package com.stacktion.textbook.book.dto;

import com.stacktion.textbook.book.entity.Book;

public record BookSummaryResponse(
        Long bookId,
        String title,
        String author,
        String publisher,
        String category,
        int price,
        int stockQuantity,
        String imageUrl,
        Book.Status status
) {

    // Book Entity를 목록 조회용 DTO로 변환
    public static BookSummaryResponse from(Book book) {
        return new BookSummaryResponse(
                book.getId(),
                book.getTitle(),
                book.getAuthor(),
                book.getPublisher(),
                book.getCategory(),
                book.getPrice(),
                book.getStockQuantity(),
                book.getImageUrl(),
                book.getStatus()
        );
    }
}