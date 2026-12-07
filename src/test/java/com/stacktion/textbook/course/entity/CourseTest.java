package com.stacktion.textbook.course.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CourseTest {

    // 테스트용 과정 생성
    private Course createCourse(boolean active) {
        return new Course(
                "백엔드 개발 과정",
                "BACKEND",
                "Java 및 Spring Boot 학습 과정",
                active
        );
    }

    @Test
    void 정상_과정_생성() {
        Course course = createCourse(true);

        assertEquals("백엔드 개발 과정", course.getName());
        assertEquals("BACKEND", course.getCategory());
        assertEquals("Java 및 Spring Boot 학습 과정",
                course.getDescription());
        assertTrue(course.isActive());
    }

    @Test
    void 비활성_과정_생성() {
        Course course = createCourse(false);

        assertFalse(course.isActive());
    }

    @Test
    void 과정명이_NULL이면_생성_실패() {
        assertThrows(IllegalArgumentException.class,
                () -> new Course(
                        null, "BACKEND", null, true));
    }

    @Test
    void 과정명이_공백이면_생성_실패() {
        assertThrows(IllegalArgumentException.class,
                () -> new Course(
                        "   ", "BACKEND", null, true));
    }

    @Test
    void 과정_분류가_NULL이면_생성_실패() {
        assertThrows(IllegalArgumentException.class,
                () -> new Course(
                        "백엔드 개발 과정", null, null, true));
    }

    @Test
    void 과정_분류가_공백이면_생성_실패() {
        assertThrows(IllegalArgumentException.class,
                () -> new Course(
                        "백엔드 개발 과정", "   ", null, true));
    }

    @Test
    void 과정명과_분류의_앞뒤_공백_제거() {
        Course course = new Course(
                "  백엔드 개발 과정  ",
                "  BACKEND  ",
                null,
                true
        );

        assertEquals("백엔드 개발 과정", course.getName());
        assertEquals("BACKEND", course.getCategory());
    }

    @Test
    void 과정_설명은_NULL_허용() {
        Course course = new Course(
                "백엔드 개발 과정",
                "BACKEND",
                null,
                true
        );

        assertNull(course.getDescription());
    }

    @Test
    void 과정_정보_수정() {
        Course course = createCourse(true);

        course.update(
                "클라우드 개발 과정",
                "CLOUD",
                "클라우드 학습 과정"
        );

        assertEquals("클라우드 개발 과정", course.getName());
        assertEquals("CLOUD", course.getCategory());
        assertEquals("클라우드 학습 과정",
                course.getDescription());
        assertTrue(course.isActive());
    }

    @Test
    void 잘못된_과정_정보로_수정_실패() {
        Course course = createCourse(true);

        assertThrows(IllegalArgumentException.class,
                () -> course.update(
                        "수정된 과정명", "", "수정된 설명"));

        assertEquals("백엔드 개발 과정", course.getName());
        assertEquals("BACKEND", course.getCategory());
        assertEquals("Java 및 Spring Boot 학습 과정",
                course.getDescription());
        assertTrue(course.isActive());
    }

    @Test
    void 과정명을_NULL로_수정_실패() {
        Course course = createCourse(true);

        assertThrows(IllegalArgumentException.class,
                () -> course.update(
                        null, "CLOUD", "수정된 설명"));

        assertEquals("백엔드 개발 과정", course.getName());
        assertEquals("BACKEND", course.getCategory());
        assertEquals("Java 및 Spring Boot 학습 과정",
                course.getDescription());
        assertTrue(course.isActive());
    }

    @Test
    void 과정명을_공백으로_수정_실패() {
        Course course = createCourse(true);

        assertThrows(IllegalArgumentException.class,
                () -> course.update(
                        "   ", "CLOUD", "수정된 설명"));

        assertEquals("백엔드 개발 과정", course.getName());
        assertEquals("BACKEND", course.getCategory());
        assertEquals("Java 및 Spring Boot 학습 과정",
                course.getDescription());
        assertTrue(course.isActive());
    }

    @Test
    void 과정_정보_수정_시_앞뒤_공백_제거() {
        Course course = createCourse(true);

        course.update(
                "  클라우드 개발 과정  ",
                "  CLOUD  ",
                "클라우드 학습 과정"
        );

        assertEquals("클라우드 개발 과정", course.getName());
        assertEquals("CLOUD", course.getCategory());
    }

    @Test
    void 과정_설명을_NULL로_수정() {
        Course course = createCourse(true);

        course.update(
                "백엔드 개발 과정",
                "BACKEND",
                null
        );

        assertNull(course.getDescription());
        assertTrue(course.isActive());
    }

    @Test
    void 과정_비활성화() {
        Course course = createCourse(true);

        course.deactivate();

        assertFalse(course.isActive());
    }

    @Test
    void 과정_재활성화() {
        Course course = createCourse(false);

        course.activate();

        assertTrue(course.isActive());
    }

    @Test
    void 과정_반복_비활성화() {
        Course course = createCourse(true);

        course.deactivate();
        course.deactivate();

        assertFalse(course.isActive());
    }

    @Test
    void 과정_반복_활성화() {
        Course course = createCourse(false);

        course.activate();
        course.activate();

        assertTrue(course.isActive());
    }
}
