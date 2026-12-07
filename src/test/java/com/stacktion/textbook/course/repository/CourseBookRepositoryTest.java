package com.stacktion.textbook.course.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.course.entity.Course;
import com.stacktion.textbook.course.entity.CourseBook;
import com.stacktion.textbook.course.entity.CourseBookId;
import com.stacktion.textbook.global.config.JpaAuditingConfig;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:coursebooktest;MODE=MySQL;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
@Import(JpaAuditingConfig.class)
class CourseBookRepositoryTest {

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private CourseBookRepository courseBookRepository;

    @Autowired
    private EntityManager entityManager;

    // 테스트용 과정 저장
    private Course saveCourse(String name) {

        return courseRepository.saveAndFlush(
                new Course(
                        name,
                        "BACKEND",
                        "테스트 과정 설명",
                        true
                )
        );
    }

    // 테스트용 교재 저장
    private Book saveBook(
            String title,
            int stockQuantity,
            Book.Status status
    ) {

        return bookRepository.saveAndFlush(
                new Book(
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
                )
        );
    }

    // 과정과 교재 연결
    private CourseBook saveCourseBook(
            Course course,
            Book book,
            boolean required
    ) {

        return courseBookRepository.saveAndFlush(
                new CourseBook(course, book, required)
        );
    }

    // 01. 과정과 교재 연결 및 복합키 저장
    @Test
    @DisplayName("과정과 교재 연결 및 복합키 저장")
    void savesCourseBookWithCompositeId() {

        Course course = saveCourse("백엔드 과정");

        Book book = saveBook(
                "Java 입문", 10, Book.Status.ON_SALE
        );

        saveCourseBook(course, book, true);

        CourseBookId id = new CourseBookId(
                course.getId(), book.getId()
        );

        entityManager.clear();

        CourseBook found = courseBookRepository.findById(id)
                .orElseThrow();

        assertThat(found.getId()).isEqualTo(id);

        assertThat(found.getCourse().getId())
                .isEqualTo(course.getId());

        assertThat(found.getBook().getId())
                .isEqualTo(book.getId());

        assertThat(found.isRequired()).isTrue();
    }

    // 02. 필수 교재 우선 정렬 및 ID 오름차순
    @Test
    @DisplayName("필수 교재 우선 및 동일 그룹 내 ID 오름차순 정렬")
    void sortsRequiredBooksFirstThenById() {

        Course course = saveCourse("백엔드 과정");

        Book optionalFirst = saveBook(
                "선택 교재 A", 10, Book.Status.ON_SALE
        );

        Book requiredFirst = saveBook(
                "필수 교재 A", 10, Book.Status.ON_SALE
        );

        Book optionalSecond = saveBook(
                "선택 교재 B", 10, Book.Status.ON_SALE
        );

        Book requiredSecond = saveBook(
                "필수 교재 B", 10, Book.Status.ON_SALE
        );

        saveCourseBook(course, optionalFirst, false);
        saveCourseBook(course, requiredSecond, true);
        saveCourseBook(course, optionalSecond, false);
        saveCourseBook(course, requiredFirst, true);

        entityManager.clear();

        var result = courseBookRepository.findPublicByCourseId(
                course.getId(),
                Book.Status.INACTIVE
        );

        assertThat(result)
                .extracting(cb -> cb.getBook().getId())
                .containsExactly(
                        requiredFirst.getId(),
                        requiredSecond.getId(),
                        optionalFirst.getId(),
                        optionalSecond.getId()
                );

        assertThat(result)
                .extracting(CourseBook::isRequired)
                .containsExactly(true, true, false, false);
    }

    // 03. 판매 중지 교재 제외
    @Test
    @DisplayName("판매 중지 교재는 과정별 공개 목록에서 제외")
    void excludesInactiveBooks() {

        Course course = saveCourse("백엔드 과정");

        Book onSale = saveBook(
                "Java 입문", 10, Book.Status.ON_SALE
        );

        Book inactive = saveBook(
                "판매 중지 교재", 10, Book.Status.INACTIVE
        );

        saveCourseBook(course, onSale, false);
        saveCourseBook(course, inactive, true);

        entityManager.clear();

        assertThat(
                courseBookRepository.findPublicByCourseId(
                        course.getId(),
                        Book.Status.INACTIVE
                )
        )
                .extracting(cb -> cb.getBook().getId())
                .containsExactly(onSale.getId());
    }

    // 04. 품절 교재 포함
    @Test
    @DisplayName("품절 교재는 과정별 공개 목록에 포함")
    void includesSoldOutBooks() {

        Course course = saveCourse("백엔드 과정");

        Book soldOut = saveBook(
                "Spring Boot 입문",
                0,
                Book.Status.SOLD_OUT
        );

        saveCourseBook(course, soldOut, true);

        entityManager.clear();

        assertThat(
                courseBookRepository.findPublicByCourseId(
                        course.getId(),
                        Book.Status.INACTIVE
                )
        )
                .extracting(cb -> cb.getBook().getStatus())
                .containsExactly(Book.Status.SOLD_OUT);
    }

    // 05. 다른 과정의 교재 제외
    @Test
    @DisplayName("요청한 과정에 연결된 교재만 조회")
    void excludesBooksFromOtherCourses() {

        Course first = saveCourse("백엔드 과정");
        Course second = saveCourse("클라우드 과정");

        Book firstBook = saveBook(
                "Java 입문", 10, Book.Status.ON_SALE
        );

        Book secondBook = saveBook(
                "클라우드 입문", 10, Book.Status.ON_SALE
        );

        saveCourseBook(first, firstBook, true);
        saveCourseBook(second, secondBook, true);

        entityManager.clear();

        assertThat(
                courseBookRepository.findPublicByCourseId(
                        first.getId(),
                        Book.Status.INACTIVE
                )
        )
                .extracting(cb -> cb.getBook().getId())
                .containsExactly(firstBook.getId());
    }

    // 06. 연결된 교재가 없는 과정
    @Test
    @DisplayName("연결된 교재가 없으면 빈 목록 반환")
    void returnsEmptyForCourseWithoutBooks() {

        Course course = saveCourse("교재 미등록 과정");

        entityManager.clear();

        assertThat(
                courseBookRepository.findPublicByCourseId(
                        course.getId(),
                        Book.Status.INACTIVE
                )
        ).isEmpty();
    }

    // 07. 하나의 교재를 여러 과정에 연결
    @Test
    @DisplayName("동일한 교재를 여러 과정에 연결 가능")
    void allowsSameBookInMultipleCourses() {

        Course first = saveCourse("백엔드 과정");
        Course second = saveCourse("클라우드 과정");

        Book book = saveBook(
                "공통 교재", 10, Book.Status.ON_SALE
        );

        saveCourseBook(first, book, true);
        saveCourseBook(second, book, false);

        entityManager.clear();

        assertThat(courseBookRepository.count())
                .isEqualTo(2);

        assertThat(
                courseBookRepository.findById(
                        new CourseBookId(
                                first.getId(), book.getId()
                        )
                ).orElseThrow().isRequired()
        ).isTrue();

        assertThat(
                courseBookRepository.findById(
                        new CourseBookId(
                                second.getId(), book.getId()
                        )
                ).orElseThrow().isRequired()
        ).isFalse();
    }

    // 08. 동일 복합키 재저장
    @Test
    @DisplayName("동일한 복합키 재저장 시 연결 행은 한 개 유지")
    void keepsSingleRowForSameCompositeId() {

        Course course = saveCourse("백엔드 과정");

        Book book = saveBook(
                "Java 입문", 10, Book.Status.ON_SALE
        );

        CourseBook courseBook =
                saveCourseBook(course, book, true);

        courseBookRepository.saveAndFlush(courseBook);

        entityManager.clear();

        assertThat(courseBookRepository.count())
                .isEqualTo(1);
    }

    // 09. 필수 여부 변경 및 DB 반영
    @Test
    @DisplayName("필수 여부 변경이 DB에 반영")
    void updatesRequiredStatus() {

        Course course = saveCourse("백엔드 과정");

        Book book = saveBook(
                "Java 입문", 10, Book.Status.ON_SALE
        );

        CourseBook courseBook =
                saveCourseBook(course, book, true);

        CourseBookId id = courseBook.getId();

        courseBook.changeRequired(false);

        courseBookRepository.saveAndFlush(courseBook);

        entityManager.clear();

        CourseBook found = courseBookRepository.findById(id)
                .orElseThrow();

        assertThat(found.isRequired()).isFalse();
        assertThat(found.getId()).isEqualTo(id);
    }

    // 10. 연결 삭제 시 과정과 교재 유지
    @Test
    @DisplayName("과정과 교재 연결 삭제 시 원본 데이터 유지")
    void deletesOnlyCourseBookAssociation() {

        Course course = saveCourse("백엔드 과정");

        Book book = saveBook(
                "Java 입문", 10, Book.Status.ON_SALE
        );

        CourseBook courseBook =
                saveCourseBook(course, book, true);

        CourseBookId id = courseBook.getId();

        courseBookRepository.deleteById(id);
        courseBookRepository.flush();

        entityManager.clear();

        assertThat(courseBookRepository.findById(id))
                .isEmpty();

        assertThat(courseRepository.findById(course.getId()))
                .isPresent();

        assertThat(bookRepository.findById(book.getId()))
                .isPresent();
    }
}