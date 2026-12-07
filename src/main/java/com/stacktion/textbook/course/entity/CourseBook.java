package com.stacktion.textbook.course.entity;

import com.stacktion.textbook.book.entity.Book;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "course_books",
        indexes = {
            @Index(name = "idx_course_books_book_id",
                   columnList = "book_id")
        })
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CourseBook {

    @EmbeddedId
    private CourseBookId id;

    @MapsId("courseId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @MapsId("bookId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @Column(name = "is_required", nullable = false)
    private boolean required;

    // 과정과 교재 연결
    public CourseBook(Course course, Book book, boolean required) {

        if (course == null || course.getId() == null) {
            throw new IllegalArgumentException("저장된 과정이 필요합니다.");
        }

        if (book == null || book.getId() == null) {
            throw new IllegalArgumentException("저장된 교재가 필요합니다.");
        }

        this.id = new CourseBookId(course.getId(), book.getId());
        this.course = course;
        this.book = book;
        this.required = required;
    }

    // 필수 교재 여부 변경
    public void changeRequired(boolean required) {
        this.required = required;
    }
}