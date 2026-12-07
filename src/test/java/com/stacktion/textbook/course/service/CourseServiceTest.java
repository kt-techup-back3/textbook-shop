package com.stacktion.textbook.course.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.course.dto.CourseResponse;
import com.stacktion.textbook.course.dto.CourseBookResponse;
import com.stacktion.textbook.course.entity.Course;
import com.stacktion.textbook.course.entity.CourseBook;
import com.stacktion.textbook.course.repository.CourseRepository;
import com.stacktion.textbook.course.repository.CourseBookRepository;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class CourseServiceTest {

    @Mock
    private CourseRepository courseRepository;

    @Mock
    private CourseBookRepository courseBookRepository;

    @InjectMocks
    private CourseService courseService;

    // 테스트용 과정 생성
    private Course createCourse(
            Long id,
            String name,
            String category,
            boolean active
    ) {

        Course course = new Course(
                name,
                category,
                "테스트 과정 설명",
                active
        );

        ReflectionTestUtils.setField(course, "id", id);

        return course;
    }

    // 테스트용 교재 생성
    private Book createBook(
            Long id,
            String title,
            int stockQuantity,
            Book.Status status
    ) {

        Book book = new Book(
                title,
                "테스트 저자",
                "테스트 출판사",
                null,
                "BACKEND",
                "테스트 교재 설명",
                28000,
                stockQuantity,
                null,
                status
        );

        ReflectionTestUtils.setField(book, "id", id);

        return book;
    }

    // 01. 과정 목록 조회 및 DTO 변환
    @Test
    @DisplayName("활성 과정 목록을 응답 DTO로 변환")
    void returnsCourseList() {

        Course course = createCourse(
                1L,
                "백엔드 개발 과정",
                "BACKEND",
                true
        );

        when(
                courseRepository.findAllByActiveTrueOrderByIdAsc()
        ).thenReturn(List.of(course));

        List<CourseResponse> response =
                courseService.getCourses();

        assertThat(response).hasSize(1);

        CourseResponse result = response.get(0);

        assertThat(result.courseId()).isEqualTo(1L);

        assertThat(result.name())
                .isEqualTo("백엔드 개발 과정");

        assertThat(result.category())
                .isEqualTo("BACKEND");

        assertThat(result.description())
                .isEqualTo("테스트 과정 설명");

        assertThat(result.isActive()).isTrue();

        verify(courseRepository)
                .findAllByActiveTrueOrderByIdAsc();

        verifyNoInteractions(courseBookRepository);
    }

    // 02. 활성 과정이 없는 경우
    @Test
    @DisplayName("활성 과정이 없으면 빈 목록 반환")
    void returnsEmptyCourseList() {

        when(
                courseRepository.findAllByActiveTrueOrderByIdAsc()
        ).thenReturn(List.of());

        List<CourseResponse> response =
                courseService.getCourses();

        assertThat(response).isEmpty();

        verify(courseRepository)
                .findAllByActiveTrueOrderByIdAsc();

        verifyNoInteractions(courseBookRepository);
    }

    // 03. 과정 목록 조회 순서 유지
    @Test
    @DisplayName("Repository에서 반환한 과정 목록 순서를 유지")
    void preservesCourseOrder() {

        Course first = createCourse(
                1L, "백엔드 과정", "BACKEND", true
        );

        Course second = createCourse(
                2L, "클라우드 과정", "CLOUD", true
        );

        when(
                courseRepository.findAllByActiveTrueOrderByIdAsc()
        ).thenReturn(List.of(first, second));

        List<CourseResponse> response =
                courseService.getCourses();

        assertThat(response)
                .extracting(CourseResponse::courseId)
                .containsExactly(1L, 2L);
    }

    // 04. 과정별 교재 목록 및 DTO 변환
    @Test
    @DisplayName("과정별 교재 정보와 필수 여부를 응답 DTO로 변환")
    void returnsCourseBookList() {

        Course course = createCourse(
                1L, "백엔드 과정", "BACKEND", true
        );

        Book book = createBook(
                10L,
                "Java 프로그래밍 입문",
                50,
                Book.Status.ON_SALE
        );

        CourseBook courseBook =
                new CourseBook(course, book, true);

        when(
                courseRepository.findByIdAndActiveTrue(1L)
        ).thenReturn(Optional.of(course));

        when(
                courseBookRepository.findPublicByCourseId(
                        1L, Book.Status.INACTIVE
                )
        ).thenReturn(List.of(courseBook));

        List<CourseBookResponse> response =
                courseService.getCourseBooks(1L);

        assertThat(response).hasSize(1);

        CourseBookResponse result = response.get(0);

        assertThat(result.bookId()).isEqualTo(10L);

        assertThat(result.title())
                .isEqualTo("Java 프로그래밍 입문");

        assertThat(result.author())
                .isEqualTo("테스트 저자");

        assertThat(result.publisher())
                .isEqualTo("테스트 출판사");

        assertThat(result.category())
                .isEqualTo("BACKEND");

        assertThat(result.price()).isEqualTo(28000);

        assertThat(result.stockQuantity()).isEqualTo(50);

        assertThat(result.imageUrl()).isNull();

        assertThat(result.status())
                .isEqualTo(Book.Status.ON_SALE);

        assertThat(result.isRequired()).isTrue();

        verify(courseRepository)
                .findByIdAndActiveTrue(1L);

        verify(courseBookRepository)
                .findPublicByCourseId(
                        1L, Book.Status.INACTIVE
                );
    }

    // 05. 필수·선택 교재 및 조회 순서 유지
    @Test
    @DisplayName("필수·선택 교재 구분과 Repository 조회 순서를 유지")
    void preservesRequiredStatusAndOrder() {

        Course course = createCourse(
                1L, "백엔드 과정", "BACKEND", true
        );

        Book optionalBook = createBook(
                10L,
                "선택 교재",
                10,
                Book.Status.ON_SALE
        );

        Book requiredBook = createBook(
                20L,
                "필수 교재",
                10,
                Book.Status.ON_SALE
        );

        CourseBook required =
                new CourseBook(course, requiredBook, true);

        CourseBook optional =
                new CourseBook(course, optionalBook, false);

        when(
                courseRepository.findByIdAndActiveTrue(1L)
        ).thenReturn(Optional.of(course));

        when(
                courseBookRepository.findPublicByCourseId(
                        1L, Book.Status.INACTIVE
                )
        ).thenReturn(List.of(required, optional));

        List<CourseBookResponse> response =
                courseService.getCourseBooks(1L);

        assertThat(response)
                .extracting(CourseBookResponse::bookId)
                .containsExactly(20L, 10L);

        assertThat(response)
                .extracting(CourseBookResponse::isRequired)
                .containsExactly(true, false);
    }

    // 06. 품절 교재 DTO 변환
    @Test
    @DisplayName("품절 교재의 판매 상태와 재고 정보를 유지")
    void returnsSoldOutBook() {

        Course course = createCourse(
                1L, "백엔드 과정", "BACKEND", true
        );

        Book soldOut = createBook(
                10L,
                "Spring Boot 입문",
                0,
                Book.Status.SOLD_OUT
        );

        CourseBook courseBook =
                new CourseBook(course, soldOut, true);

        when(
                courseRepository.findByIdAndActiveTrue(1L)
        ).thenReturn(Optional.of(course));

        when(
                courseBookRepository.findPublicByCourseId(
                        1L, Book.Status.INACTIVE
                )
        ).thenReturn(List.of(courseBook));

        List<CourseBookResponse> response =
                courseService.getCourseBooks(1L);

        assertThat(response).hasSize(1);

        assertThat(response.get(0).status())
                .isEqualTo(Book.Status.SOLD_OUT);

        assertThat(response.get(0).stockQuantity())
                .isZero();
    }

    // 07. 연결된 교재가 없는 경우
    @Test
    @DisplayName("과정에 연결된 공개 교재가 없으면 빈 목록 반환")
    void returnsEmptyCourseBookList() {

        Course course = createCourse(
                1L, "백엔드 과정", "BACKEND", true
        );

        when(
                courseRepository.findByIdAndActiveTrue(1L)
        ).thenReturn(Optional.of(course));

        when(
                courseBookRepository.findPublicByCourseId(
                        1L, Book.Status.INACTIVE
                )
        ).thenReturn(List.of());

        List<CourseBookResponse> response =
                courseService.getCourseBooks(1L);

        assertThat(response).isEmpty();

        verify(courseBookRepository)
                .findPublicByCourseId(
                        1L, Book.Status.INACTIVE
                );
    }

    // 08. 존재하지 않거나 비활성화된 과정
    @Test
    @DisplayName("조회할 수 없는 과정은 COURSE_NOT_FOUND")
    void throwsCourseNotFound() {

        when(
                courseRepository.findByIdAndActiveTrue(999L)
        ).thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                courseService.getCourseBooks(999L)
        ).isInstanceOfSatisfying(
                CustomException.class,
                exception -> assertThat(
                        exception.getErrorCode()
                ).isEqualTo(ErrorCode.COURSE_NOT_FOUND)
        );

        verify(courseRepository)
                .findByIdAndActiveTrue(999L);

        verifyNoInteractions(courseBookRepository);
    }
}