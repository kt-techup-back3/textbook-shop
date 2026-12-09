package com.stacktion.textbook.book.dto;

import com.stacktion.textbook.book.entity.Book;

public record BookUpdateResponse(
        Long bookId
) {

    public static BookUpdateResponse from(Book book) {
        return new BookUpdateResponse(book.getId());
    }
}