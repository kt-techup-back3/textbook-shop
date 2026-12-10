package com.stacktion.textbook.book.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import java.util.Optional;

import com.stacktion.textbook.book.dto.BookCreateRequest;
import com.stacktion.textbook.book.dto.BookCreateResponse;
import com.stacktion.textbook.book.dto.BookStatusUpdateRequest;
import com.stacktion.textbook.book.dto.BookStatusUpdateResponse;
import com.stacktion.textbook.book.dto.BookUpdateRequest;
import com.stacktion.textbook.book.dto.BookUpdateResponse;
import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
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

    // 수정 대상 교재 생성 및 조회 설정
    private Book mockExistingBook(Book.Status status) {
        return mockExistingBook(status,
                status == Book.Status.SOLD_OUT ? 0 : 10);
    }

    private Book mockExistingBook(Book.Status status, int stock) {
        Book book = new Book("Java 프로그래밍 입문", "테스트 저자", "테스트 출판사",
                "9780000000019", "BACKEND", "Java 기본 문법 학습", 28000,
                stock, "https://example.com/book.jpg", status);
        ReflectionTestUtils.setField(book, "id", 21L);
        when(bookRepository.findById(21L)).thenReturn(Optional.of(book));
        return book;
    }

    private void assertUpdateErrorCode(BookUpdateRequest request, ErrorCode code) {
        assertThatThrownBy(() -> adminBookService.updateBook(21L, request))
                .isInstanceOfSatisfying(CustomException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    private void verifyNoIsbnCheck() {
        verify(bookRepository, never()).existsByIsbnAndIdNot(
                nullable(String.class), nullable(Long.class));
    }

    // 18. 전체 수정 및 정규화
    @Test
    @DisplayName("전체 수정 시 8개 필드 정규화 및 교재 ID 반환")
    void updatesAllFields() {
        Book book = mockExistingBook(Book.Status.ON_SALE);
        BookUpdateRequest request = new BookUpdateRequest();
        request.setTitle("  Spring Boot 입문  ");
        request.setAuthor("  새 저자  ");
        request.setPublisher("  새 출판사  ");
        request.setIsbn("  9790000000001  ");
        request.setCategory("  cloud  ");
        request.setDescription("  새 설명  ");
        request.setPrice(32000);
        request.setImageUrl("  https://example.com/new.jpg  ");
        BookUpdateResponse response = adminBookService.updateBook(21L, request);
        assertThat(response.bookId()).isEqualTo(21L);
        assertThat(book.getTitle()).isEqualTo("Spring Boot 입문");
        assertThat(book.getAuthor()).isEqualTo("새 저자");
        assertThat(book.getPublisher()).isEqualTo("새 출판사");
        assertThat(book.getIsbn()).isEqualTo("9790000000001");
        assertThat(book.getCategory()).isEqualTo("CLOUD");
        assertThat(book.getDescription()).isEqualTo("새 설명");
        assertThat(book.getPrice()).isEqualTo(32000);
        assertThat(book.getImageUrl()).isEqualTo("https://example.com/new.jpg");
        assertThat(book.getStockQuantity()).isEqualTo(10);
        assertThat(book.getStatus()).isEqualTo(Book.Status.ON_SALE);
        verify(bookRepository).existsByIsbnAndIdNot("9790000000001", 21L);
        verify(bookRepository).flush();
        verify(bookRepository, never()).saveAndFlush(any(Book.class));
        verify(bookRepository, never()).save(any(Book.class));
    }

    // 19. 부분 수정
    @Test
    @DisplayName("가격만 수정하면 나머지 필드는 기존 값 유지")
    void updatesPriceOnly() {
        Book book = mockExistingBook(Book.Status.ON_SALE);
        BookUpdateRequest request = new BookUpdateRequest();
        request.setPrice(30000);
        assertThat(adminBookService.updateBook(21L, request).bookId()).isEqualTo(21L);
        assertThat(book.getPrice()).isEqualTo(30000);
        assertThat(book.getTitle()).isEqualTo("Java 프로그래밍 입문");
        assertThat(book.getAuthor()).isEqualTo("테스트 저자");
        assertThat(book.getPublisher()).isEqualTo("테스트 출판사");
        assertThat(book.getIsbn()).isEqualTo("9780000000019");
        assertThat(book.getCategory()).isEqualTo("BACKEND");
        assertThat(book.getDescription()).isEqualTo("Java 기본 문법 학습");
        assertThat(book.getImageUrl()).isEqualTo("https://example.com/book.jpg");
        assertThat(book.getStockQuantity()).isEqualTo(10);
        assertThat(book.getStatus()).isEqualTo(Book.Status.ON_SALE);
        verifyNoIsbnCheck();
        verify(bookRepository).flush();
    }

    // 20. 각 필드의 독립적인 부분 수정
    @Test
    @DisplayName("title만 수정하면 나머지 필드는 기존 값 유지")
    void updatesTitleOnly() {

        Book book = mockExistingBook(Book.Status.ON_SALE);
        BookUpdateRequest request = new BookUpdateRequest();
        request.setTitle("새 제목");

        adminBookService.updateBook(21L, request);

        assertThat(book.getTitle())
                .isEqualTo("새 제목");
        assertThat(book.getAuthor())
                .isEqualTo("테스트 저자");
        assertThat(book.getPublisher())
                .isEqualTo("테스트 출판사");
        assertThat(book.getIsbn())
                .isEqualTo("9780000000019");
        assertThat(book.getCategory())
                .isEqualTo("BACKEND");
        assertThat(book.getDescription())
                .isEqualTo("Java 기본 문법 학습");
        assertThat(book.getImageUrl())
                .isEqualTo("https://example.com/book.jpg");
        assertThat(book.getPrice()).isEqualTo(28000);
        assertThat(book.getStockQuantity()).isEqualTo(10);
        assertThat(book.getStatus()).isEqualTo(Book.Status.ON_SALE);

        verifyNoIsbnCheck();
        verify(bookRepository).flush();
    }

    @Test
    @DisplayName("author만 수정하면 나머지 필드는 기존 값 유지")
    void updatesAuthorOnly() {

        Book book = mockExistingBook(Book.Status.ON_SALE);
        BookUpdateRequest request = new BookUpdateRequest();
        request.setAuthor("새 저자");

        adminBookService.updateBook(21L, request);

        assertThat(book.getTitle())
                .isEqualTo("Java 프로그래밍 입문");
        assertThat(book.getAuthor())
                .isEqualTo("새 저자");
        assertThat(book.getPublisher())
                .isEqualTo("테스트 출판사");
        assertThat(book.getIsbn())
                .isEqualTo("9780000000019");
        assertThat(book.getCategory())
                .isEqualTo("BACKEND");
        assertThat(book.getDescription())
                .isEqualTo("Java 기본 문법 학습");
        assertThat(book.getImageUrl())
                .isEqualTo("https://example.com/book.jpg");
        assertThat(book.getPrice()).isEqualTo(28000);
        assertThat(book.getStockQuantity()).isEqualTo(10);
        assertThat(book.getStatus()).isEqualTo(Book.Status.ON_SALE);

        verifyNoIsbnCheck();
        verify(bookRepository).flush();
    }

    @Test
    @DisplayName("publisher만 수정하면 나머지 필드는 기존 값 유지")
    void updatesPublisherOnly() {

        Book book = mockExistingBook(Book.Status.ON_SALE);
        BookUpdateRequest request = new BookUpdateRequest();
        request.setPublisher("새 출판사");

        adminBookService.updateBook(21L, request);

        assertThat(book.getTitle())
                .isEqualTo("Java 프로그래밍 입문");
        assertThat(book.getAuthor())
                .isEqualTo("테스트 저자");
        assertThat(book.getPublisher())
                .isEqualTo("새 출판사");
        assertThat(book.getIsbn())
                .isEqualTo("9780000000019");
        assertThat(book.getCategory())
                .isEqualTo("BACKEND");
        assertThat(book.getDescription())
                .isEqualTo("Java 기본 문법 학습");
        assertThat(book.getImageUrl())
                .isEqualTo("https://example.com/book.jpg");
        assertThat(book.getPrice()).isEqualTo(28000);
        assertThat(book.getStockQuantity()).isEqualTo(10);
        assertThat(book.getStatus()).isEqualTo(Book.Status.ON_SALE);

        verifyNoIsbnCheck();
        verify(bookRepository).flush();
    }

    @Test
    @DisplayName("isbn만 수정하면 나머지 필드는 기존 값 유지")
    void updatesIsbnOnly() {

        Book book = mockExistingBook(Book.Status.ON_SALE);
        BookUpdateRequest request = new BookUpdateRequest();
        request.setIsbn("9790000000001");

        adminBookService.updateBook(21L, request);

        assertThat(book.getTitle())
                .isEqualTo("Java 프로그래밍 입문");
        assertThat(book.getAuthor())
                .isEqualTo("테스트 저자");
        assertThat(book.getPublisher())
                .isEqualTo("테스트 출판사");
        assertThat(book.getIsbn())
                .isEqualTo("9790000000001");
        assertThat(book.getCategory())
                .isEqualTo("BACKEND");
        assertThat(book.getDescription())
                .isEqualTo("Java 기본 문법 학습");
        assertThat(book.getImageUrl())
                .isEqualTo("https://example.com/book.jpg");
        assertThat(book.getPrice()).isEqualTo(28000);
        assertThat(book.getStockQuantity()).isEqualTo(10);
        assertThat(book.getStatus()).isEqualTo(Book.Status.ON_SALE);

        verify(bookRepository)
                .existsByIsbnAndIdNot("9790000000001", 21L);
        verify(bookRepository).flush();
    }

    @Test
    @DisplayName("category만 수정하면 나머지 필드는 기존 값 유지")
    void updatesCategoryOnly() {

        Book book = mockExistingBook(Book.Status.ON_SALE);
        BookUpdateRequest request = new BookUpdateRequest();
        request.setCategory("cloud");

        adminBookService.updateBook(21L, request);

        assertThat(book.getTitle())
                .isEqualTo("Java 프로그래밍 입문");
        assertThat(book.getAuthor())
                .isEqualTo("테스트 저자");
        assertThat(book.getPublisher())
                .isEqualTo("테스트 출판사");
        assertThat(book.getIsbn())
                .isEqualTo("9780000000019");
        assertThat(book.getCategory())
                .isEqualTo("CLOUD");
        assertThat(book.getDescription())
                .isEqualTo("Java 기본 문법 학습");
        assertThat(book.getImageUrl())
                .isEqualTo("https://example.com/book.jpg");
        assertThat(book.getPrice()).isEqualTo(28000);
        assertThat(book.getStockQuantity()).isEqualTo(10);
        assertThat(book.getStatus()).isEqualTo(Book.Status.ON_SALE);

        verifyNoIsbnCheck();
        verify(bookRepository).flush();
    }

    @Test
    @DisplayName("description만 수정하면 나머지 필드는 기존 값 유지")
    void updatesDescriptionOnly() {

        Book book = mockExistingBook(Book.Status.ON_SALE);
        BookUpdateRequest request = new BookUpdateRequest();
        request.setDescription("새 설명");

        adminBookService.updateBook(21L, request);

        assertThat(book.getTitle())
                .isEqualTo("Java 프로그래밍 입문");
        assertThat(book.getAuthor())
                .isEqualTo("테스트 저자");
        assertThat(book.getPublisher())
                .isEqualTo("테스트 출판사");
        assertThat(book.getIsbn())
                .isEqualTo("9780000000019");
        assertThat(book.getCategory())
                .isEqualTo("BACKEND");
        assertThat(book.getDescription())
                .isEqualTo("새 설명");
        assertThat(book.getImageUrl())
                .isEqualTo("https://example.com/book.jpg");
        assertThat(book.getPrice()).isEqualTo(28000);
        assertThat(book.getStockQuantity()).isEqualTo(10);
        assertThat(book.getStatus()).isEqualTo(Book.Status.ON_SALE);

        verifyNoIsbnCheck();
        verify(bookRepository).flush();
    }

    @Test
    @DisplayName("imageUrl만 수정하면 나머지 필드는 기존 값 유지")
    void updatesImageUrlOnly() {

        Book book = mockExistingBook(Book.Status.ON_SALE);
        BookUpdateRequest request = new BookUpdateRequest();
        request.setImageUrl("https://example.com/new.jpg");

        adminBookService.updateBook(21L, request);

        assertThat(book.getTitle())
                .isEqualTo("Java 프로그래밍 입문");
        assertThat(book.getAuthor())
                .isEqualTo("테스트 저자");
        assertThat(book.getPublisher())
                .isEqualTo("테스트 출판사");
        assertThat(book.getIsbn())
                .isEqualTo("9780000000019");
        assertThat(book.getCategory())
                .isEqualTo("BACKEND");
        assertThat(book.getDescription())
                .isEqualTo("Java 기본 문법 학습");
        assertThat(book.getImageUrl())
                .isEqualTo("https://example.com/new.jpg");
        assertThat(book.getPrice()).isEqualTo(28000);
        assertThat(book.getStockQuantity()).isEqualTo(10);
        assertThat(book.getStatus()).isEqualTo(Book.Status.ON_SALE);

        verifyNoIsbnCheck();
        verify(bookRepository).flush();
    }

    // 21. 선택 입력값 삭제
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    @DisplayName("명시적인 null 및 공백은 선택 입력값 삭제")
    void clearsOptionalFields(String value) {
        Book book = mockExistingBook(Book.Status.ON_SALE);
        BookUpdateRequest request = new BookUpdateRequest();
        request.setPublisher(value);
        request.setIsbn(value);
        request.setDescription(value);
        request.setImageUrl(value);
        adminBookService.updateBook(21L, request);

        assertThat(book.getPublisher()).isNull();
        assertThat(book.getIsbn()).isNull();
        assertThat(book.getDescription()).isNull();
        assertThat(book.getImageUrl()).isNull();
        assertThat(book.getTitle()).isEqualTo("Java 프로그래밍 입문");
        assertThat(book.getAuthor()).isEqualTo("테스트 저자");
        assertThat(book.getCategory()).isEqualTo("BACKEND");
        assertThat(book.getPrice()).isEqualTo(28000);
        verifyNoIsbnCheck();
        verify(bookRepository).flush();
    }

    // 22. 재고 및 판매 상태 유지
    @ParameterizedTest
    @CsvSource({"ON_SALE,10", "SOLD_OUT,0", "INACTIVE,10", "INACTIVE,0"})
    @DisplayName("판매 상태와 관계없이 기본 정보 수정 및 재고 유지")
    void preservesStockAndStatus(Book.Status status, int stock) {
        Book book = mockExistingBook(status, stock);
        BookUpdateRequest request = new BookUpdateRequest();
        request.setPrice(0);
        adminBookService.updateBook(21L, request);

        assertThat(book.getPrice()).isZero();
        assertThat(book.getStockQuantity()).isEqualTo(stock);
        assertThat(book.getStatus()).isEqualTo(status);
        verify(bookRepository).flush();
    }

    // 23. 교재 미존재
    @Test
    @DisplayName("존재하지 않는 교재 수정 시 BOOK_NOT_FOUND")
    void rejectsMissingBookOnUpdate() {
        when(bookRepository.findById(21L)).thenReturn(Optional.empty());
        BookUpdateRequest request = new BookUpdateRequest();
        request.setPrice(30000);
        assertUpdateErrorCode(request, ErrorCode.BOOK_NOT_FOUND);
        verifyNoIsbnCheck();
        verify(bookRepository, never()).flush();
    }

    // 24. 자신의 ISBN 유지
    @Test
    @DisplayName("기존 ISBN을 다시 입력하면 자기 자신을 제외하여 검사")
    void allowsOwnIsbnOnUpdate() {
        Book book = mockExistingBook(Book.Status.ON_SALE);
        BookUpdateRequest request = new BookUpdateRequest();
        request.setIsbn("9780000000019");
        request.setPrice(30000);
        adminBookService.updateBook(21L, request);

        assertThat(book.getIsbn()).isEqualTo("9780000000019");
        assertThat(book.getPrice()).isEqualTo(30000);
        verify(bookRepository).existsByIsbnAndIdNot("9780000000019", 21L);
        verify(bookRepository).flush();
    }

    // 25. 다른 교재 ISBN 중복
    @ParameterizedTest
    @ValueSource(strings = {"9790000000001", " 9790000000001 "})
    @DisplayName("다른 교재 ISBN 중복 시 변경 및 flush 이전 거부")
    void rejectsDuplicateIsbnOnUpdate(String isbn) {
        Book book = mockExistingBook(Book.Status.ON_SALE);
        when(bookRepository.existsByIsbnAndIdNot("9790000000001", 21L)).thenReturn(true);
        BookUpdateRequest request = new BookUpdateRequest();
        request.setIsbn(isbn);
        request.setPrice(30000);
        assertUpdateErrorCode(request, ErrorCode.DUPLICATE_ISBN);
        assertThat(book.getIsbn()).isEqualTo("9780000000019");
        assertThat(book.getPrice()).isEqualTo(28000);
        verify(bookRepository, never()).flush();
    }

    // 26. DB 중복 키 예외 변환
    @ParameterizedTest
    @CsvSource({"23000,1062", "23505,23505"})
    @DisplayName("수정 flush 중 MySQL 및 H2 중복 키 예외 변환")
    void convertsDuplicateKeyOnUpdate(String state, int code) {
        mockExistingBook(Book.Status.ON_SALE);
        BookUpdateRequest request = new BookUpdateRequest();
        request.setIsbn("9790000000001");
        doThrow(new DataIntegrityViolationException("Duplicate key",
                new SQLException("Duplicate key", state, code)))
                .when(bookRepository).flush();
        assertUpdateErrorCode(request, ErrorCode.DUPLICATE_ISBN);
        verify(bookRepository).existsByIsbnAndIdNot("9790000000001", 21L);
        verify(bookRepository).flush();
    }

    // 27. 중첩된 중복 키 예외
    @Test
    @DisplayName("수정 중 중첩된 SQL 중복 키 예외 변환")
    void convertsNestedDuplicateKeyOnUpdate() {
        mockExistingBook(Book.Status.ON_SALE);
        BookUpdateRequest request = new BookUpdateRequest();
        request.setIsbn("9790000000001");
        doThrow(new DataIntegrityViolationException("Duplicate key",
                new RuntimeException(new SQLException("Duplicate entry", "23000", 1062))))
                .when(bookRepository).flush();
        assertUpdateErrorCode(request, ErrorCode.DUPLICATE_ISBN);
    }

    // 28. 기타 무결성 예외 전달
    @ParameterizedTest
    @CsvSource({"23000,1048", "23513,23513"})
    @DisplayName("수정 중 비중복 무결성 예외는 그대로 전달")
    void propagatesOtherIntegrityViolationsOnUpdate(String state, int code) {
        mockExistingBook(Book.Status.ON_SALE);
        BookUpdateRequest request = new BookUpdateRequest();
        request.setIsbn("9790000000001");
        DataIntegrityViolationException exception = new DataIntegrityViolationException(
                "Integrity violation", new SQLException("Integrity violation", state, code));
        doThrow(exception).when(bookRepository).flush();
        assertThatThrownBy(() -> adminBookService.updateBook(21L, request)).isSameAs(exception);
    }

    // 29. ISBN 미수정 또는 삭제 시 중복 키 오분류 방지
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("ISBN 생략 또는 삭제 시 중복 키 예외를 ISBN 오류로 변환하지 않음")
    void propagatesDuplicateKeyWithoutNewIsbn(boolean clearIsbn) {
        mockExistingBook(Book.Status.ON_SALE);
        BookUpdateRequest request = new BookUpdateRequest();
        request.setPrice(30000);
        if (clearIsbn) {
            request.setIsbn(null);
        }
        DataIntegrityViolationException exception = new DataIntegrityViolationException(
                "Duplicate key", new SQLException("Duplicate entry", "23000", 1062));
        doThrow(exception).when(bookRepository).flush();
        assertThatThrownBy(() -> adminBookService.updateBook(21L, request)).isSameAs(exception);
        verifyNoIsbnCheck();
    }

    // 30. 낙관적 락 충돌 전달
    @Test
    @DisplayName("낙관적 락 충돌 예외는 변환하지 않고 그대로 전달")
    void propagatesOptimisticLockFailureOnUpdate() {
        mockExistingBook(Book.Status.ON_SALE);
        BookUpdateRequest request = new BookUpdateRequest();
        request.setPrice(30000);
        ObjectOptimisticLockingFailureException exception =
                new ObjectOptimisticLockingFailureException(Book.class, 21L);
        doThrow(exception).when(bookRepository).flush();
        assertThatThrownBy(() -> adminBookService.updateBook(21L, request)).isSameAs(exception);
        verify(bookRepository).flush();
    }

    // 관리자 교재 판매 상태 변경
    private void assertStatusErrorCode(Book.Status status, ErrorCode code) {
        assertThatThrownBy(() -> adminBookService.updateBookStatus(
                21L, new BookStatusUpdateRequest(status)))
                .isInstanceOfSatisfying(CustomException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(code));
        verify(bookRepository, never()).flush();
    }

    // 31. 판매 중인 교재 판매 중지
    @Test
    @DisplayName("판매 중인 교재 판매 중지 성공")
    void deactivatesOnSaleBook() {
        Book book = mockExistingBook(Book.Status.ON_SALE, 10);
        BookStatusUpdateResponse response = adminBookService.updateBookStatus(
                21L, new BookStatusUpdateRequest(Book.Status.INACTIVE));
        assertThat(response.bookId()).isEqualTo(21L);
        assertThat(response.status()).isEqualTo(Book.Status.INACTIVE);
        assertThat(book.getStatus()).isEqualTo(Book.Status.INACTIVE);
        assertThat(book.getStockQuantity()).isEqualTo(10);
        verify(bookRepository).flush();
        verifyNoIsbnCheck();
        verify(bookRepository, never()).save(any(Book.class));
        verify(bookRepository, never()).saveAndFlush(any(Book.class));
    }

    // 32. 품절 교재 판매 중지
    @Test
    @DisplayName("품절 교재 판매 중지 성공")
    void deactivatesSoldOutBook() {
        Book book = mockExistingBook(Book.Status.SOLD_OUT, 0);
        BookStatusUpdateResponse response = adminBookService.updateBookStatus(
                21L, new BookStatusUpdateRequest(Book.Status.INACTIVE));
        assertThat(response.bookId()).isEqualTo(21L);
        assertThat(response.status()).isEqualTo(Book.Status.INACTIVE);
        assertThat(book.getStatus()).isEqualTo(Book.Status.INACTIVE);
        assertThat(book.getStockQuantity()).isEqualTo(0);
        verify(bookRepository).flush();
        verifyNoIsbnCheck();
        verify(bookRepository, never()).save(any(Book.class));
        verify(bookRepository, never()).saveAndFlush(any(Book.class));
    }

    // 33. 재고가 있는 교재 판매 재개
    @Test
    @DisplayName("재고가 있는 교재 판매 재개 성공")
    void resumesBookWithStock() {
        Book book = mockExistingBook(Book.Status.INACTIVE, 10);
        BookStatusUpdateResponse response = adminBookService.updateBookStatus(
                21L, new BookStatusUpdateRequest(Book.Status.ON_SALE));
        assertThat(response.bookId()).isEqualTo(21L);
        assertThat(response.status()).isEqualTo(Book.Status.ON_SALE);
        assertThat(book.getStatus()).isEqualTo(Book.Status.ON_SALE);
        assertThat(book.getStockQuantity()).isEqualTo(10);
        verify(bookRepository).flush();
        verifyNoIsbnCheck();
        verify(bookRepository, never()).save(any(Book.class));
        verify(bookRepository, never()).saveAndFlush(any(Book.class));
    }

    // 34. 재고 없는 판매 재개 거부
    @Test
    @DisplayName("재고 0인 교재 판매 재개 시 INVALID_STOCK_STATUS")
    void rejectsResumeWithoutStock() {
        Book book = mockExistingBook(Book.Status.INACTIVE, 0);
        assertStatusErrorCode(Book.Status.ON_SALE, ErrorCode.INVALID_STOCK_STATUS);
        assertThat(book.getStatus()).isEqualTo(Book.Status.INACTIVE);
        assertThat(book.getStockQuantity()).isZero();
    }

    // 35. 품절 직접 지정 거부
    @Test
    @DisplayName("SOLD_OUT 직접 지정 시 조회 이전 INVALID_INPUT")
    void rejectsDirectSoldOutStatus() {
        assertStatusErrorCode(Book.Status.SOLD_OUT, ErrorCode.INVALID_INPUT);
        verify(bookRepository, never()).findById(21L);
    }

    // 36. null 상태 거부
    @Test
    @DisplayName("null 상태 요청 시 조회 이전 INVALID_INPUT")
    void rejectsNullStatus() {
        assertStatusErrorCode(null, ErrorCode.INVALID_INPUT);
        verify(bookRepository, never()).findById(21L);
    }

    // 37. 교재 미존재
    @Test
    @DisplayName("존재하지 않는 교재 상태 변경 시 BOOK_NOT_FOUND")
    void rejectsMissingBookOnStatusUpdate() {
        when(bookRepository.findById(21L)).thenReturn(Optional.empty());
        assertStatusErrorCode(Book.Status.INACTIVE, ErrorCode.BOOK_NOT_FOUND);
    }

    // 38. 동일 상태 재지정
    @ParameterizedTest
    @CsvSource({"ON_SALE,10", "INACTIVE,10", "INACTIVE,0"})
    @DisplayName("동일 판매 상태 재지정 성공 및 재고 유지")
    void allowsSameStatus(Book.Status status, int stock) {
        Book book = mockExistingBook(status, stock);
        BookStatusUpdateResponse response = adminBookService.updateBookStatus(
                21L, new BookStatusUpdateRequest(status));
        assertThat(response.bookId()).isEqualTo(21L);
        assertThat(response.status()).isEqualTo(status);
        assertThat(book.getStatus()).isEqualTo(status);
        assertThat(book.getStockQuantity()).isEqualTo(stock);
        verify(bookRepository).flush();
    }

    // 39. 낙관적 락 충돌 전달
    @Test
    @DisplayName("판매 상태 변경 중 낙관적 락 충돌 예외 그대로 전달")
    void propagatesOptimisticLockFailureOnStatusUpdate() {
        mockExistingBook(Book.Status.ON_SALE);
        ObjectOptimisticLockingFailureException exception =
                new ObjectOptimisticLockingFailureException(Book.class, 21L);
        doThrow(exception).when(bookRepository).flush();
        assertThatThrownBy(() -> adminBookService.updateBookStatus(
                21L, new BookStatusUpdateRequest(Book.Status.INACTIVE)))
                .isSameAs(exception);
        verify(bookRepository).flush();
    }
}
