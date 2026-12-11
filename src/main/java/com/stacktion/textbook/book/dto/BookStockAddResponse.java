package com.stacktion.textbook.book.dto;

import com.stacktion.textbook.book.entity.Book;

public record BookStockAddResponse(

        Long bookId,
        int stockQuantity,
        Book.Status status

) {

    // Book Entity를 재고 추가용 DTO로 변환
    public static BookStockAddResponse from(Book book) {
        return new BookStockAddResponse(
                book.getId(),
                book.getStockQuantity(),
                book.getStatus()
        );
    }
}