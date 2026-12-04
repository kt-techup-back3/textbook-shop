package com.stacktion.textbook.book.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import com.stacktion.textbook.book.dto.BookDetailResponse;
import com.stacktion.textbook.book.dto.BookPageResponse;
import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class BookServiceTest {

    @Mock
    private BookRepository bookRepository;

    @InjectMocks
    private BookService bookService;

    // 테스트용 교재 생성
    private Book createBook() {
        return new Book(
                "Java 프로그래밍 입문",
                "테스트 저자",
                "테스트 출판사",
                null,
                "BACKEND",
                "Java 기본 문법 학습",
                28000,
                50,
                null,
                Book.Status.ON_SALE
        );
    }

    // 공통 입력값 예외 검증
    private void assertInvalidInput(Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(
                        CustomException.class,
                        exception -> assertThat(
                                exception.getErrorCode()
                        ).isEqualTo(ErrorCode.INVALID_INPUT)
                );

        verifyNoInteractions(bookRepository);
    }

    // 01. 교재 목록 조회 및 DTO 변환
    @Test
    @DisplayName("교재 목록을 응답 DTO로 변환")
    void returnsBookPage() {

        when(bookRepository.searchPublicBooks(
                isNull(),
                isNull(),
                eq(Book.Status.INACTIVE),
                any(Pageable.class)
        )).thenReturn(new PageImpl<>(List.of(createBook())));

        BookPageResponse response = bookService.getBooks(
                null, null, 0, 20, null
        );

        assertThat(response.content()).hasSize(1);
        assertThat(response.totalElements()).isEqualTo(1);
        assertThat(response.content().get(0).title())
                .isEqualTo("Java 프로그래밍 입문");
        assertThat(response.content().get(0).price())
                .isEqualTo(28000);
    }

    // 02. 음수 페이지 거부
    @Test
    @DisplayName("페이지 번호가 음수이면 INVALID_INPUT")
    void rejectsNegativePage() {

        assertInvalidInput(() ->
                bookService.getBooks(null, null, -1, 20, null)
        );
    }

    // 03. 페이지 크기 0 거부
    @Test
    @DisplayName("페이지 크기가 0이면 INVALID_INPUT")
    void rejectsZeroSize() {

        assertInvalidInput(() ->
                bookService.getBooks(null, null, 0, 0, null)
        );
    }

    // 04. 최대 페이지 크기 초과 거부
    @Test
    @DisplayName("페이지 크기가 100을 초과하면 INVALID_INPUT")
    void rejectsOversizedPage() {

        assertInvalidInput(() ->
                bookService.getBooks(null, null, 0, 101, null)
        );
    }

    // 05. 허용되지 않은 정렬 필드
    @Test
    @DisplayName("허용되지 않은 정렬 필드는 INVALID_INPUT")
    void rejectsInvalidSortField() {

        assertInvalidInput(() ->
                bookService.getBooks(
                        null, null, 0, 20, "author,asc"
                )
        );
    }

    // 06. 잘못된 정렬 방향
    @Test
    @DisplayName("잘못된 정렬 방향은 INVALID_INPUT")
    void rejectsInvalidSortDirection() {

        assertInvalidInput(() ->
                bookService.getBooks(
                        null, null, 0, 20, "price,abc"
                )
        );
    }

    // 07. 잘못된 정렬 형식
    @Test
    @DisplayName("정렬 방향이 누락되면 INVALID_INPUT")
    void rejectsInvalidSortFormat() {

        assertInvalidInput(() ->
                bookService.getBooks(
                        null, null, 0, 20, "price"
                )
        );
    }

    // 08. 빈 검색 조건 정규화
    @Test
    @DisplayName("빈 문자열과 공백 검색 조건은 null로 변환")
    void normalizesBlankParameters() {

        when(bookRepository.searchPublicBooks(
                isNull(),
                isNull(),
                eq(Book.Status.INACTIVE),
                any(Pageable.class)
        )).thenReturn(Page.empty());

        bookService.getBooks("   ", "", 0, 20, null);

        verify(bookRepository).searchPublicBooks(
                isNull(),
                isNull(),
                eq(Book.Status.INACTIVE),
                any(Pageable.class)
        );
    }

    // 09. 검색어 공백 및 카테고리 대문자 처리
    @Test
    @DisplayName("검색어 공백 제거 및 카테고리 대문자 변환")
    void normalizesSearchParameters() {

        when(bookRepository.searchPublicBooks(
                eq("Java"),
                eq("BACKEND"),
                eq(Book.Status.INACTIVE),
                any(Pageable.class)
        )).thenReturn(Page.empty());

        bookService.getBooks(
                "  Java  ", "  backend  ", 0, 20, null
        );

        verify(bookRepository).searchPublicBooks(
                eq("Java"),
                eq("BACKEND"),
                eq(Book.Status.INACTIVE),
                any(Pageable.class)
        );
    }

    // 10. LIKE 특수문자 이스케이프
    @Test
    @DisplayName("LIKE 특수문자 %, _, !를 이스케이프 처리")
    void escapesLikeSpecialCharacters() {

        when(bookRepository.searchPublicBooks(
                eq("!%!_!!"),
                isNull(),
                eq(Book.Status.INACTIVE),
                any(Pageable.class)
        )).thenReturn(Page.empty());

        bookService.getBooks("%_!", null, 0, 20, null);

        verify(bookRepository).searchPublicBooks(
                eq("!%!_!!"),
                isNull(),
                eq(Book.Status.INACTIVE),
                any(Pageable.class)
        );
    }

    // 11. 기본 정렬 정책
    @Test
    @DisplayName("기본 정렬은 createdAt DESC, id ASC")
    void appliesDefaultSort() {

        when(bookRepository.searchPublicBooks(
                isNull(),
                isNull(),
                eq(Book.Status.INACTIVE),
                any(Pageable.class)
        )).thenReturn(Page.empty());

        bookService.getBooks(null, null, 0, 20, null);

        ArgumentCaptor<Pageable> captor =
                ArgumentCaptor.forClass(Pageable.class);

        verify(bookRepository).searchPublicBooks(
                isNull(),
                isNull(),
                eq(Book.Status.INACTIVE),
                captor.capture()
        );

        Pageable pageable = captor.getValue();

        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(20);

        assertThat(pageable.getSort()).containsExactly(
                Sort.Order.desc("createdAt"),
                Sort.Order.asc("id")
        );
    }

    // 12. 사용자 지정 정렬 및 페이징
    @Test
    @DisplayName("가격 정렬 및 페이징에 ID 2차 정렬 적용")
    void appliesCustomSortAndPagination() {

        when(bookRepository.searchPublicBooks(
                isNull(),
                isNull(),
                eq(Book.Status.INACTIVE),
                any(Pageable.class)
        )).thenReturn(Page.empty());

        bookService.getBooks(
                null, null, 2, 5, "price,asc"
        );

        ArgumentCaptor<Pageable> captor =
                ArgumentCaptor.forClass(Pageable.class);

        verify(bookRepository).searchPublicBooks(
                isNull(),
                isNull(),
                eq(Book.Status.INACTIVE),
                captor.capture()
        );

        Pageable pageable = captor.getValue();

        assertThat(pageable.getPageNumber()).isEqualTo(2);
        assertThat(pageable.getPageSize()).isEqualTo(5);

        assertThat(pageable.getSort()).containsExactly(
                Sort.Order.asc("price"),
                Sort.Order.asc("id")
        );
    }

    // 13. 정상 교재 상세 조회
    @Test
    @DisplayName("교재 상세 정보를 응답 DTO로 변환")
    void returnsBookDetail() {

        when(bookRepository.findByIdAndStatusNot(
                1L, Book.Status.INACTIVE
        )).thenReturn(Optional.of(createBook()));

        BookDetailResponse response = bookService.getBook(1L);

        assertThat(response.title())
                .isEqualTo("Java 프로그래밍 입문");

        assertThat(response.description())
                .isEqualTo("Java 기본 문법 학습");

        assertThat(response.price()).isEqualTo(28000);

        assertThat(response.status())
                .isEqualTo(Book.Status.ON_SALE);

        verify(bookRepository).findByIdAndStatusNot(
                1L, Book.Status.INACTIVE
        );
    }

    // 14. 존재하지 않거나 판매 중지된 교재
    @Test
    @DisplayName("조회할 수 없는 교재는 BOOK_NOT_FOUND")
    void throwsBookNotFound() {

        when(bookRepository.findByIdAndStatusNot(
                999L, Book.Status.INACTIVE
        )).thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                bookService.getBook(999L)
        ).isInstanceOfSatisfying(
                CustomException.class,
                exception -> assertThat(
                        exception.getErrorCode()
                ).isEqualTo(ErrorCode.BOOK_NOT_FOUND)
        );
    }
}