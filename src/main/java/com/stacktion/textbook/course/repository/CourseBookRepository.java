package com.stacktion.textbook.course.repository;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.course.entity.CourseBook;
import com.stacktion.textbook.course.entity.CourseBookId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CourseBookRepository
        extends JpaRepository<CourseBook, CourseBookId> {

    // 공개 과정별 교재 목록 조회
    // 판매 중지 교재 제외 및 N+1 문제 방지
    @Query("""
            SELECT cb FROM CourseBook cb
            JOIN FETCH cb.book b
            WHERE cb.course.id = :courseId
            AND b.status <> :excludedStatus
            ORDER BY cb.required DESC, b.id ASC
            """)
    List<CourseBook> findPublicByCourseId(
            @Param("courseId") Long courseId,
            @Param("excludedStatus") Book.Status excludedStatus
    );
}