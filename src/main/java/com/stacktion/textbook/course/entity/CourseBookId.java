package com.stacktion.textbook.course.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Embeddable
@Getter
@EqualsAndHashCode
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CourseBookId implements Serializable {

    private static final long serialVersionUID = 1L;

    @Column(name = "course_id", nullable = false)
    private Long courseId;

    @Column(name = "book_id", nullable = false)
    private Long bookId;

    public CourseBookId(Long courseId, Long bookId) {
        this.courseId = courseId;
        this.bookId = bookId;
    }
}