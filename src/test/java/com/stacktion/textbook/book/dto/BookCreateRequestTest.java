package com.stacktion.textbook.book.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import com.stacktion.textbook.book.entity.Book;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

class BookCreateRequestTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    private BookCreateRequest request(
            String title,
            String author,
            String publisher,
            String isbn,
            String category,
            String description,
            Integer price,
            Integer stockQuantity,
            String imageUrl,
            Book.Status status) {

        return new BookCreateRequest(
                title, author, publisher, isbn,
                category, description, price,
                stockQuantity, imageUrl, status
        );
    }

    private BookCreateRequest validRequest() {
        return request(
                "Java 입문", "홍길동", "테스트 출판사",
                "9780000000019", "BACKEND", "교재 설명",
                28000, 10, "https://example.com/book.jpg",
                Book.Status.ON_SALE
        );
    }

    private void assertValid(BookCreateRequest request) {
        assertThat(validator.validate(request)).isEmpty();
    }

    private void assertInvalid(
            BookCreateRequest request,
            String fieldName) {

        Set<ConstraintViolation<BookCreateRequest>> violations =
                validator.validate(request);

        assertThat(violations)
                .anyMatch(violation ->
                        violation.getPropertyPath()
                                .toString().equals(fieldName));
    }

    @Test
    @DisplayName("모든 필드가 정상인 등록 요청은 허용한다")
    void validBookCreateRequest() {
        assertValid(validRequest());
    }

    @Test
    @DisplayName("필수값만 입력한 등록 요청은 허용한다")
    void requiredFieldsOnly() {
        assertValid(request(
                "Java 입문", "홍길동", null,
                null, "BACKEND", null,
                28000, 10, null, null
        ));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    @DisplayName("교재명이 없거나 공백이면 거부한다")
    void invalidTitle(String title) {
        assertInvalid(request(
                title, "홍길동", null,
                null, "BACKEND", null,
                28000, 10, null, null
        ), "title");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    @DisplayName("저자가 없거나 공백이면 거부한다")
    void invalidAuthor(String author) {
        assertInvalid(request(
                "Java 입문", author, null,
                null, "BACKEND", null,
                28000, 10, null, null
        ), "author");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    @DisplayName("카테고리가 없거나 공백이면 거부한다")
    void invalidCategory(String category) {
        assertInvalid(request(
                "Java 입문", "홍길동", null,
                null, category, null,
                28000, 10, null, null
        ), "category");
    }

    @Test
    @DisplayName("문자열 최대 길이의 경계값은 허용한다")
    void maximumLengthAllowed() {

        String imageUrl = "https://example.com/"
                + "a".repeat(480);

        assertValid(request(
                "가".repeat(200),
                "가".repeat(100),
                "가".repeat(100),
                null,
                "A".repeat(50),
                "가".repeat(4000),
                28000, 10, imageUrl, null
        ));
    }

    @Test
    @DisplayName("교재명 200자 초과는 거부한다")
    void titleTooLong() {
        assertInvalid(request(
                "가".repeat(201), "홍길동", null,
                null, "BACKEND", null,
                28000, 10, null, null
        ), "title");
    }

    @Test
    @DisplayName("저자 100자 초과는 거부한다")
    void authorTooLong() {
        assertInvalid(request(
                "Java 입문", "가".repeat(101), null,
                null, "BACKEND", null,
                28000, 10, null, null
        ), "author");
    }

    @Test
    @DisplayName("출판사 100자 초과는 거부한다")
    void publisherTooLong() {
        assertInvalid(request(
                "Java 입문", "홍길동", "가".repeat(101),
                null, "BACKEND", null,
                28000, 10, null, null
        ), "publisher");
    }

    @Test
    @DisplayName("카테고리 50자 초과는 거부한다")
    void categoryTooLong() {
        assertInvalid(request(
                "Java 입문", "홍길동", null,
                null, "A".repeat(51), null,
                28000, 10, null, null
        ), "category");
    }

    @Test
    @DisplayName("설명 4000자 초과는 거부한다")
    void descriptionTooLong() {
        assertInvalid(request(
                "Java 입문", "홍길동", null,
                null, "BACKEND", "가".repeat(4001),
                28000, 10, null, null
        ), "description");
    }

    @Test
    @DisplayName("가격이 null이면 거부한다")
    void nullPrice() {
        assertInvalid(request(
                "Java 입문", "홍길동", null,
                null, "BACKEND", null,
                null, 10, null, null
        ), "price");
    }

    @Test
    @DisplayName("음수 가격은 거부한다")
    void negativePrice() {
        assertInvalid(request(
                "Java 입문", "홍길동", null,
                null, "BACKEND", null,
                -1, 10, null, null
        ), "price");
    }

    @Test
    @DisplayName("재고가 null이면 거부한다")
    void nullStockQuantity() {
        assertInvalid(request(
                "Java 입문", "홍길동", null,
                null, "BACKEND", null,
                28000, null, null, null
        ), "stockQuantity");
    }

    @Test
    @DisplayName("음수 재고는 거부한다")
    void negativeStockQuantity() {
        assertInvalid(request(
                "Java 입문", "홍길동", null,
                null, "BACKEND", null,
                28000, -1, null, null
        ), "stockQuantity");
    }

    @Test
    @DisplayName("가격과 재고가 0이면 허용한다")
    void zeroPriceAndStockQuantity() {
        assertValid(request(
                "Java 입문", "홍길동", null,
                null, "BACKEND", null,
                0, 0, null, null
        ));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "   ",
            "9780000000019",
            "9790000000001",
            " 9780000000019 "
    })
    @DisplayName("선택 입력 및 유효한 ISBN은 허용한다")
    void validIsbn(String isbn) {
        assertValid(request(
                "Java 입문", "홍길동", null,
                isbn, "BACKEND", null,
                28000, 10, null, null
        ));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "9780000000010",
            "9770000000003",
            "978000000001",
            "97800000000190",
            "978000000001X",
            "978-0-00-000001-9"
    })
    @DisplayName("잘못된 ISBN 형식은 거부한다")
    void invalidIsbn(String isbn) {
        assertInvalid(request(
                "Java 입문", "홍길동", null,
                isbn, "BACKEND", null,
                28000, 10, null, null
        ), "isbn");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "   ",
            "https://example.com/book.jpg",
            "http://example.com/book.jpg?size=large",
            "HTTPS://EXAMPLE.COM/book.jpg",
            "http://localhost:8080/book.jpg",
            " https://example.com/book.jpg "
    })
    @DisplayName("선택 입력 및 유효한 이미지 URL은 허용한다")
    void validImageUrl(String imageUrl) {
        assertValid(request(
                "Java 입문", "홍길동", null,
                null, "BACKEND", null,
                28000, 10, imageUrl, null
        ));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "ftp://example.com/book.jpg",
            "javascript:alert(1)",
            "data:image/png;base64,AAAA",
            "/images/book.jpg",
            "example.com/book.jpg",
            "http:///book.jpg",
            "https://exa mple.com/book.jpg",
            "http://my_cdn.example.com/book.jpg"
    })
    @DisplayName("잘못된 이미지 URL은 거부한다")
    void invalidImageUrl(String imageUrl) {
        assertInvalid(request(
                "Java 입문", "홍길동", null,
                null, "BACKEND", null,
                28000, 10, imageUrl, null
        ), "imageUrl");
    }

    @Test
    @DisplayName("이미지 URL 500자 초과는 거부한다")
    void imageUrlTooLong() {

        String imageUrl = "https://example.com/"
                + "a".repeat(481);

        assertInvalid(request(
                "Java 입문", "홍길동", null,
                null, "BACKEND", null,
                28000, 10, imageUrl, null
        ), "imageUrl");
    }
}