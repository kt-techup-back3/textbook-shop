package com.stacktion.textbook.book.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.SQLException;

import com.stacktion.textbook.book.dto.BookCreateRequest;
import com.stacktion.textbook.book.dto.BookCreateResponse;
import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AdminBookServiceTest {

    @Mock
    private BookRepository bookRepository;

    @InjectMocks
    private AdminBookService adminBookService;

    // 테스트용 등록 요청 생성
    private BookCreateRequest createRequest(
            String isbn,
            int stockQuantity,
            Book.Status status
    ) {
        return new BookCreateRequest(
                "Java 프로그래밍 입문",
                "테스트 저자",
                "테스트 출판사",
                isbn,
                "BACKEND",
                "Java 기본 문법 학습",
                28000,
                stockQuantity,
                "https://example.com/book.jpg",
                status
        );
    }

    // 저장 성공 시 생성된 ID 설정
    private void mockSuccessfulSave() {
        when(bookRepository.saveAndFlush(any(Book.class)))
                .thenAnswer(invocation -> {
                    Book book = invocation.getArgument(0);
                    ReflectionTestUtils.setField(book, "id", 21L);
                    return book;
                });
    }

    // Repository에 전달된 교재 확인
    private Book captureSavedBook() {
        ArgumentCaptor<Book> captor =
                ArgumentCaptor.forClass(Book.class);

        verify(bookRepository).saveAndFlush(captor.capture());

        return captor.getValue();
    }

    // 공통 예외 코드 검증
    private void assertErrorCode(
            BookCreateRequest request,
            ErrorCode expectedErrorCode
    ) {
        assertThatThrownBy(() ->
                adminBookService.createBook(request)
        ).isInstanceOfSatisfying(
                CustomException.class,
                exception -> assertThat(exception.getErrorCode())
                        .isEqualTo(expectedErrorCode)
        );
    }

    // 01. 정상 교재 등록
    @Test
    @DisplayName("정상 교재 등록 시 생성된 교재 ID 반환")
    void createsBookSuccessfully() {

        mockSuccessfulSave();

        BookCreateRequest request = createRequest(
                "9780000000019",
                10,
                Book.Status.ON_SALE
        );

        BookCreateResponse response =
                adminBookService.createBook(request);

        Book savedBook = captureSavedBook();

        assertThat(response.bookId()).isEqualTo(21L);
        assertThat(savedBook.getTitle())
                .isEqualTo("Java 프로그래밍 입문");
        assertThat(savedBook.getAuthor())
                .isEqualTo("테스트 저자");
        assertThat(savedBook.getPublisher())
                .isEqualTo("테스트 출판사");
        assertThat(savedBook.getIsbn())
                .isEqualTo("9780000000019");
        assertThat(savedBook.getCategory())
                .isEqualTo("BACKEND");
        assertThat(savedBook.getDescription())
                .isEqualTo("Java 기본 문법 학습");
        assertThat(savedBook.getPrice()).isEqualTo(28000);
        assertThat(savedBook.getStockQuantity()).isEqualTo(10);
        assertThat(savedBook.getImageUrl())
                .isEqualTo("https://example.com/book.jpg");
        assertThat(savedBook.getStatus())
                .isEqualTo(Book.Status.ON_SALE);

        verify(bookRepository).existsByIsbn("9780000000019");
    }

    // 02. 문자열 정규화
    @Test
    @DisplayName("문자열 앞뒤 공백 제거 및 카테고리 대문자 변환")
    void normalizesRequestFields() {

        mockSuccessfulSave();

        BookCreateRequest request = new BookCreateRequest(
                "  Java 입문  ",
                "  테스트 저자  ",
                "  테스트 출판사  ",
                "  9780000000019  ",
                "  backend  ",
                "  테스트 설명  ",
                28000,
                10,
                "  https://example.com/book.jpg  ",
                Book.Status.ON_SALE
        );

        adminBookService.createBook(request);

        Book savedBook = captureSavedBook();

        assertThat(savedBook.getTitle()).isEqualTo("Java 입문");
        assertThat(savedBook.getAuthor()).isEqualTo("테스트 저자");
        assertThat(savedBook.getPublisher())
                .isEqualTo("테스트 출판사");
        assertThat(savedBook.getIsbn())
                .isEqualTo("9780000000019");
        assertThat(savedBook.getCategory()).isEqualTo("BACKEND");
        assertThat(savedBook.getDescription())
                .isEqualTo("테스트 설명");
        assertThat(savedBook.getImageUrl())
                .isEqualTo("https://example.com/book.jpg");

        verify(bookRepository).existsByIsbn("9780000000019");
    }

    // 03. 선택 입력값 정규화
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    @DisplayName("비어 있는 선택 입력값은 null로 저장")
    void normalizesEmptyOptionalFields(String value) {

        mockSuccessfulSave();

        BookCreateRequest request = new BookCreateRequest(
                "Java 입문",
                "테스트 저자",
                value,
                value,
                "BACKEND",
                value,
                28000,
                10,
                value,
                Book.Status.ON_SALE
        );

        adminBookService.createBook(request);

        Book savedBook = captureSavedBook();

        assertThat(savedBook.getPublisher()).isNull();
        assertThat(savedBook.getIsbn()).isNull();
        assertThat(savedBook.getDescription()).isNull();
        assertThat(savedBook.getImageUrl()).isNull();

        verify(bookRepository, never())
                .existsByIsbn(nullable(String.class));
    }

    // 04. 재고가 있는 경우 상태 자동 결정
    @Test
    @DisplayName("판매 상태 생략 및 재고 양수이면 ON_SALE")
    void defaultsToOnSaleWhenStockExists() {

        mockSuccessfulSave();

        adminBookService.createBook(
                createRequest(null, 10, null)
        );

        assertThat(captureSavedBook().getStatus())
                .isEqualTo(Book.Status.ON_SALE);
    }

    // 05. 재고가 없는 경우 상태 자동 결정
    @Test
    @DisplayName("판매 상태 생략 및 재고 0이면 SOLD_OUT")
    void defaultsToSoldOutWhenStockIsZero() {

        mockSuccessfulSave();

        adminBookService.createBook(
                createRequest(null, 0, null)
        );

        assertThat(captureSavedBook().getStatus())
                .isEqualTo(Book.Status.SOLD_OUT);
    }

    // 06. 명시적 품절 상태
    @Test
    @DisplayName("재고 0인 교재는 SOLD_OUT 상태로 등록 가능")
    void allowsSoldOutWithZeroStock() {

        mockSuccessfulSave();

        adminBookService.createBook(
                createRequest(null, 0, Book.Status.SOLD_OUT)
        );

        assertThat(captureSavedBook().getStatus())
                .isEqualTo(Book.Status.SOLD_OUT);
    }

    // 07. 판매 중지 상태
    @ParameterizedTest
    @ValueSource(ints = {0, 10})
    @DisplayName("INACTIVE 상태는 재고와 관계없이 등록 가능")
    void allowsInactiveRegardlessOfStock(int stockQuantity) {

        mockSuccessfulSave();

        adminBookService.createBook(
                createRequest(
                        null,
                        stockQuantity,
                        Book.Status.INACTIVE
                )
        );

        Book savedBook = captureSavedBook();

        assertThat(savedBook.getStatus())
                .isEqualTo(Book.Status.INACTIVE);
        assertThat(savedBook.getStockQuantity())
                .isEqualTo(stockQuantity);
    }

    // 08. 재고 없는 판매 중 상태 거부
    @Test
    @DisplayName("재고 0인 ON_SALE 요청은 DB 접근 전에 거부")
    void rejectsOnSaleWithoutStock() {

        assertErrorCode(
                createRequest(
                        "9780000000019",
                        0,
                        Book.Status.ON_SALE
                ),
                ErrorCode.INVALID_STOCK_STATUS
        );

        verify(bookRepository, never())
                .existsByIsbn(nullable(String.class));

        verify(bookRepository, never())
                .saveAndFlush(any(Book.class));
    }

    // 09. 재고 있는 품절 상태 거부
    @Test
    @DisplayName("재고가 양수인 SOLD_OUT 요청은 DB 접근 전에 거부")
    void rejectsSoldOutWithStock() {

        assertErrorCode(
                createRequest(
                        "9780000000019",
                        10,
                        Book.Status.SOLD_OUT
                ),
                ErrorCode.INVALID_STOCK_STATUS
        );

        verify(bookRepository, never())
                .existsByIsbn(nullable(String.class));

        verify(bookRepository, never())
                .saveAndFlush(any(Book.class));
    }

    // 10. ISBN 중복 등록 거부
    @Test
    @DisplayName("이미 등록된 ISBN은 DUPLICATE_ISBN 반환")
    void rejectsDuplicateIsbn() {

        when(bookRepository.existsByIsbn("9780000000019"))
                .thenReturn(true);

        assertErrorCode(
                createRequest(
                        "9780000000019",
                        10,
                        Book.Status.ON_SALE
                ),
                ErrorCode.DUPLICATE_ISBN
        );

        verify(bookRepository, never())
                .saveAndFlush(any(Book.class));
    }

    // 11. ISBN 공백을 이용한 중복 우회 방지
    @Test
    @DisplayName("앞뒤 공백이 포함된 ISBN도 중복 등록 거부")
    void rejectsDuplicateIsbnIgnoringWhitespace() {

        when(bookRepository.existsByIsbn("9780000000019"))
                .thenReturn(true);

        assertErrorCode(
                createRequest(
                        " 9780000000019 ",
                        10,
                        Book.Status.ON_SALE
                ),
                ErrorCode.DUPLICATE_ISBN
        );

        verify(bookRepository).existsByIsbn("9780000000019");

        verify(bookRepository, never())
                .saveAndFlush(any(Book.class));
    }

    // 12. MySQL 중복 키 예외 변환
    @Test
    @DisplayName("MySQL 중복 키 예외를 DUPLICATE_ISBN으로 변환")
    void convertsMySqlDuplicateKeyException() {

        SQLException sqlException = new SQLException(
                "Duplicate entry",
                "23000",
                1062
        );

        when(bookRepository.saveAndFlush(any(Book.class)))
                .thenThrow(new DataIntegrityViolationException(
                        "Duplicate key",
                        sqlException
                ));

        assertErrorCode(
                createRequest(
                        "9780000000019",
                        10,
                        Book.Status.ON_SALE
                ),
                ErrorCode.DUPLICATE_ISBN
        );
    }

    // 13. H2 중복 키 예외 변환
    @Test
    @DisplayName("H2 중복 키 예외를 DUPLICATE_ISBN으로 변환")
    void convertsH2DuplicateKeyException() {

        SQLException sqlException = new SQLException(
                "Unique index violation",
                "23505",
                23505
        );

        when(bookRepository.saveAndFlush(any(Book.class)))
                .thenThrow(new DataIntegrityViolationException(
                        "Duplicate key",
                        sqlException
                ));

        assertErrorCode(
                createRequest(
                        "9780000000019",
                        10,
                        Book.Status.ON_SALE
                ),
                ErrorCode.DUPLICATE_ISBN
        );
    }

    // 14. 중첩된 SQL 예외 탐색
    @Test
    @DisplayName("중첩된 예외에서도 중복 키 원인을 탐색")
    void detectsNestedDuplicateKeyException() {

        SQLException sqlException = new SQLException(
                "Duplicate entry",
                "23000",
                1062
        );

        RuntimeException nestedException =
                new RuntimeException(sqlException);

        when(bookRepository.saveAndFlush(any(Book.class)))
                .thenThrow(new DataIntegrityViolationException(
                        "Duplicate key",
                        nestedException
                ));

        assertErrorCode(
                createRequest(
                        "9780000000019",
                        10,
                        Book.Status.ON_SALE
                ),
                ErrorCode.DUPLICATE_ISBN
        );
    }

    // 15. 다른 무결성 예외는 그대로 전달
    @Test
    @DisplayName("중복 키가 아닌 무결성 예외는 그대로 전달")
    void propagatesOtherIntegrityViolations() {

        SQLException sqlException = new SQLException(
                "Check constraint violation",
                "23513",
                23513
        );

        DataIntegrityViolationException exception =
                new DataIntegrityViolationException(
                        "Integrity violation",
                        sqlException
                );

        when(bookRepository.saveAndFlush(any(Book.class)))
                .thenThrow(exception);

        assertThatThrownBy(() ->
                adminBookService.createBook(
                        createRequest(
                                "9780000000019",
                                10,
                                Book.Status.ON_SALE
                        )
                )
        ).isSameAs(exception);
    }

    // 16. ISBN이 없는 경우 중복 키 예외 오분류 방지
    @Test
    @DisplayName("ISBN이 없으면 중복 키 예외를 ISBN 오류로 변환하지 않음")
    void doesNotConvertDuplicateKeyWithoutIsbn() {

        SQLException sqlException = new SQLException(
                "Duplicate entry",
                "23000",
                1062
        );

        DataIntegrityViolationException exception =
                new DataIntegrityViolationException(
                        "Duplicate key",
                        sqlException
                );

        when(bookRepository.saveAndFlush(any(Book.class)))
                .thenThrow(exception);

        assertThatThrownBy(() ->
                adminBookService.createBook(
                        createRequest(
                                null,
                                10,
                                Book.Status.ON_SALE
                        )
                )
        ).isSameAs(exception);

        verify(bookRepository, never())
                .existsByIsbn(nullable(String.class));
    }

    // 17. MySQL 비중복 무결성 예외 오분류 방지
    @Test
    @DisplayName("MySQL SQLState가 23000이어도 중복 키가 아니면 그대로 전달")
    void doesNotConvertNonDuplicateMySqlIntegrityError() {

        SQLException sqlException = new SQLException(
                "Column cannot be null",
                "23000",
                1048
        );

        DataIntegrityViolationException exception =
                new DataIntegrityViolationException(
                        "Integrity violation",
                        sqlException
                );

        when(bookRepository.saveAndFlush(any(Book.class)))
                .thenThrow(exception);

        assertThatThrownBy(() ->
                adminBookService.createBook(
                        createRequest(
                                "9780000000019",
                                10,
                                Book.Status.ON_SALE
                        )
                )
        ).isSameAs(exception);
    }
}