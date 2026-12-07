package com.stacktion.textbook.course.entity;

import com.stacktion.textbook.book.entity.Book;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class CourseBookTest {

    // 테스트용 과정 생성
    private Course createCourse(Long id) {
        Course course = new Course(
                "백엔드 개발 과정",
                "BACKEND",
                "Java 및 Spring Boot 학습 과정",
                true
        );

        ReflectionTestUtils.setField(course, "id", id);

        return course;
    }

    // 테스트용 교재 생성
    private Book createBook(Long id) {
        Book book = new Book(
                "Java 프로그래밍 입문",
                "테스트 저자",
                "테스트 출판사",
                null,
                "BACKEND",
                "Java 기초 학습 교재",
                28000,
                10,
                null,
                Book.Status.ON_SALE
        );

        ReflectionTestUtils.setField(book, "id", id);

        return book;
    }

    @Test
    void 필수_교재_연결() {
        Course course = createCourse(1L);
        Book book = createBook(10L);

        CourseBook courseBook = new CourseBook(
                course, book, true);

        assertEquals(course, courseBook.getCourse());
        assertEquals(book, courseBook.getBook());
        assertTrue(courseBook.isRequired());
    }

    @Test
    void 선택_교재_연결() {
        Course course = createCourse(1L);
        Book book = createBook(10L);

        CourseBook courseBook = new CourseBook(
                course, book, false);

        assertFalse(courseBook.isRequired());
    }

    @Test
    void 복합키_정상_생성() {
        Course course = createCourse(1L);
        Book book = createBook(10L);

        CourseBook courseBook = new CourseBook(
                course, book, true);

        assertNotNull(courseBook.getId());
        assertEquals(1L, courseBook.getId().getCourseId());
        assertEquals(10L, courseBook.getId().getBookId());
    }

    @Test
    void 과정이_NULL이면_연결_실패() {
        Book book = createBook(10L);

        assertThrows(IllegalArgumentException.class,
                () -> new CourseBook(null, book, true));
    }

    @Test
    void 교재가_NULL이면_연결_실패() {
        Course course = createCourse(1L);

        assertThrows(IllegalArgumentException.class,
                () -> new CourseBook(course, null, true));
    }

    @Test
    void 과정_ID가_없으면_연결_실패() {
        Course course = createCourse(null);
        Book book = createBook(10L);

        assertThrows(IllegalArgumentException.class,
                () -> new CourseBook(course, book, true));
    }

    @Test
    void 교재_ID가_없으면_연결_실패() {
        Course course = createCourse(1L);
        Book book = createBook(null);

        assertThrows(IllegalArgumentException.class,
                () -> new CourseBook(course, book, true));
    }

    @Test
    void 필수_교재를_선택_교재로_변경() {
        CourseBook courseBook = new CourseBook(
                createCourse(1L), createBook(10L), true);

        courseBook.changeRequired(false);

        assertFalse(courseBook.isRequired());
    }

    @Test
    void 선택_교재를_필수_교재로_변경() {
        CourseBook courseBook = new CourseBook(
                createCourse(1L), createBook(10L), false);

        courseBook.changeRequired(true);

        assertTrue(courseBook.isRequired());
    }

    @Test
    void 필수_여부_변경_시_복합키_유지() {
        CourseBook courseBook = new CourseBook(
                createCourse(1L), createBook(10L), true);

        CourseBookId originalId = courseBook.getId();

        courseBook.changeRequired(false);

        assertEquals(originalId, courseBook.getId());
        assertEquals(1L, courseBook.getId().getCourseId());
        assertEquals(10L, courseBook.getId().getBookId());
    }

    @Test
    void 동일한_복합키는_동등함() {
        CourseBookId first = new CourseBookId(1L, 10L);
        CourseBookId second = new CourseBookId(1L, 10L);

        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
    }

    @Test
    void 과정_ID가_다르면_다른_복합키() {
        CourseBookId first = new CourseBookId(1L, 10L);
        CourseBookId second = new CourseBookId(2L, 10L);

        assertNotEquals(first, second);
    }

    @Test
    void 교재_ID가_다르면_다른_복합키() {
        CourseBookId first = new CourseBookId(1L, 10L);
        CourseBookId second = new CourseBookId(1L, 20L);

        assertNotEquals(first, second);
    }
}
