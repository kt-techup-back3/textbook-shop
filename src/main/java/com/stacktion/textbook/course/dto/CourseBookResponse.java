package com.stacktion.textbook.course.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.course.entity.CourseBook;

public record CourseBookResponse(
        Long bookId,
        String title,
        String author,
        String publisher,
        String category,
        int price,
        int stockQuantity,
        String imageUrl,
        Book.Status status,
        @JsonProperty("isRequired") boolean isRequired
) {

    // CourseBook Entity를 과정별 교재 조회용 DTO로 변환
    public static CourseBookResponse from(CourseBook courseBook) {

        Book book = courseBook.getBook();

        return new CourseBookResponse(
                book.getId(),
                book.getTitle(),
                book.getAuthor(),
                book.getPublisher(),
                book.getCategory(),
                book.getPrice(),
                book.getStockQuantity(),
                book.getImageUrl(),
                book.getStatus(),
                courseBook.isRequired()
        );
    }
}