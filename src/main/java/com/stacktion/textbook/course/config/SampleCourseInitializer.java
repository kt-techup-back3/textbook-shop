package com.stacktion.textbook.course.config;

import java.util.List;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.course.entity.Course;
import com.stacktion.textbook.course.entity.CourseBook;
import com.stacktion.textbook.course.repository.CourseBookRepository;
import com.stacktion.textbook.course.repository.CourseRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 서버가 켜질 때 시연용 과정(카테고리) 4개와 과정마다 임시 교재 1~2권을 자동으로 넣어 줍니다.
 *
 * - 교재 목록 화면 왼쪽 "과정별 교재" 탭에 보이는 데이터예요. (화면 시연용)
 * - 같은 이름의 과정이 이미 있으면 그 과정은 건너뛰어요. (서버를 여러 번 켜도 중복 X)
 * - 교재도 같은 제목이 이미 있으면 새로 만들지 않고 있는 교재를 연결해요.
 * - SampleBookInitializer(샘플 교재 자동 등록)와 같은 방식이에요.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SampleCourseInitializer implements ApplicationRunner {

    private final CourseRepository courseRepository;
    private final CourseBookRepository courseBookRepository;
    private final BookRepository bookRepository;

    // 과정 하나 = 이름 + 카테고리 + 설명 + 임시 교재들
    private record SampleCourse(String name, String category, String description, List<SampleBook> books) {
    }

    // 임시 교재 하나 (required = 과정 필수 교재 여부)
    private record SampleBook(String title, String category, String description,
                              int price, int stock, boolean required) {
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {

        List<SampleCourse> samples = List.of(
                new SampleCourse("프로그래밍 BOOK", "프로그래밍",
                        "프로그래밍을 처음 배우는 분을 위한 과정입니다.",
                        List.of(
                                new SampleBook("자바 프로그래밍 첫걸음", "프로그래밍",
                                        "(임시 교재) 변수·조건문·반복문부터 클래스까지 자바 기초 문법을 예제로 익힙니다.",
                                        21000, 20, true),
                                new SampleBook("파이썬으로 배우는 알고리즘", "프로그래밍",
                                        "(임시 교재) 정렬·탐색 같은 기본 알고리즘을 파이썬 코드로 쉽게 풀어 봅니다.",
                                        24000, 15, false))),

                new SampleCourse("C / C# / C++ BOOK", "C 계열 언어",
                        "C, C#, C++ 언어를 배우는 과정입니다.",
                        List.of(
                                new SampleBook("C 언어 기초 다지기", "C 계열 언어",
                                        "(임시 교재) 포인터와 메모리 구조까지 C 언어의 핵심을 차근차근 설명합니다.",
                                        19000, 20, true),
                                new SampleBook("C#과 C++ 한 번에 이해하기", "C 계열 언어",
                                        "(임시 교재) 두 언어의 공통점과 차이점을 비교하며 객체지향 문법을 익힙니다.",
                                        27000, 0, false))),   // 재고 0 → 품절 화면 시연용

                new SampleCourse("데이터 BOOK", "데이터",
                        "데이터를 다루고 분석하는 과정입니다.",
                        List.of(
                                new SampleBook("데이터 분석 입문 with SQL", "데이터",
                                        "(임시 교재) SQL 로 데이터를 꺼내고 묶고 정리하는 방법을 실습 위주로 배웁니다.",
                                        23000, 15, true))),

                new SampleCourse("웹 개발 BOOK", "웹 개발",
                        "웹 화면과 서버를 함께 만들어 보는 과정입니다.",
                        List.of(
                                new SampleBook("HTML·CSS·JS 따라 만들기", "웹 개발",
                                        "(임시 교재) 간단한 쇼핑몰 화면을 직접 만들며 HTML·CSS·JavaScript 를 익힙니다.",
                                        17000, 25, true)))
        );

        // 지금 DB에 있는 과정 이름들 (중복 확인용)
        List<String> existingNames = courseRepository.findAll().stream()
                .map(Course::getName)
                .toList();

        for (SampleCourse sample : samples) {
            if (existingNames.contains(sample.name())) {
                continue;   // 이미 있으면 건너뛰기
            }

            Course course = courseRepository.save(
                    new Course(sample.name(), sample.category(), sample.description(), true));

            for (SampleBook sampleBook : sample.books()) {
                Book book = findOrCreateBook(sampleBook);
                courseBookRepository.save(new CourseBook(course, book, sampleBook.required()));
            }
            log.info("[샘플 과정] '{}' 등록 (교재 {}권)", sample.name(), sample.books().size());
        }
    }

    // 같은 제목의 교재가 있으면 그대로 쓰고, 없으면 새로 만든다
    private Book findOrCreateBook(SampleBook sampleBook) {
        return bookRepository.findAll().stream()
                .filter(book -> book.getTitle().equals(sampleBook.title()))
                .findFirst()
                .orElseGet(() -> bookRepository.save(new Book(
                        sampleBook.title(), "STACKTION", "STACKTION BOOKS",
                        null, sampleBook.category(), sampleBook.description(),
                        sampleBook.price(), sampleBook.stock(), null,
                        sampleBook.stock() > 0 ? Book.Status.ON_SALE : Book.Status.SOLD_OUT)));
    }
}
