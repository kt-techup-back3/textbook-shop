package com.stacktion.textbook.book.dto;

import com.stacktion.textbook.book.entity.Book;

public record BookCreateResponse(
        Long bookId
) {

    public static BookCreateResponse from(Book book) {
        return new BookCreateResponse(book.getId());
    }
}