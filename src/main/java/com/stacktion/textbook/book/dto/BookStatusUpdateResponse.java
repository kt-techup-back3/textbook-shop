package com.stacktion.textbook.book.dto;

import com.stacktion.textbook.book.entity.Book;

public record BookStatusUpdateResponse(
        Long bookId,
        Book.Status status
) {

    public static BookStatusUpdateResponse from(Book book) {
        return new BookStatusUpdateResponse(
                book.getId(),
                book.getStatus()
        );
    }
}