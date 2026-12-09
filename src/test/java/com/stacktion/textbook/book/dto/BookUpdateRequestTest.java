package com.stacktion.textbook.book.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

class BookUpdateRequestTest {

    private static ValidatorFactory factory;
    private static Validator validator;
    private static JsonMapper objectMapper;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
        objectMapper = JsonMapper.builder().build();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    // JSON 요청을 수정 DTO로 변환
    private BookUpdateRequest request(String json) {
        return objectMapper.readValue(
                json, BookUpdateRequest.class
        );
    }

    // 정상 입력 검증
    private void assertValid(BookUpdateRequest request) {
        assertThat(validator.validate(request)).isEmpty();
    }

    // 필드별 검증 오류 확인
    private void assertInvalid(
            BookUpdateRequest request,
            String fieldName) {

        Set<ConstraintViolation<BookUpdateRequest>> violations =
                validator.validate(request);

        assertThat(violations)
                .anyMatch(violation ->
                        violation.getPropertyPath()
                                .toString().equals(fieldName));
    }

    // 필드별 검증 오류 및 메시지 확인
    private void assertInvalid(
            BookUpdateRequest request,
            String fieldName,
            String message) {

        assertThat(validator.validate(request))
                .anyMatch(violation ->
                        violation.getPropertyPath()
                                .toString().equals(fieldName)
                        && violation.getMessage().equals(message));
    }

    // 수정 불가 필드의 예외 발생 원인 확인
    private void assertRejectedField(
            String json,
            String fieldName) {

        assertThatThrownBy(() -> request(json))
                .isInstanceOf(JacksonException.class)
                .hasRootCauseInstanceOf(
                        IllegalArgumentException.class
                )
                .hasRootCauseMessage(
                        "수정할 수 없는 필드입니다: " + fieldName
                );
    }

    // ------------------------------------------------------------------
    // 정상 요청 및 부분 수정
    // ------------------------------------------------------------------

    // 01. 전체 필드 수정
    @Test
    @DisplayName("모든 수정 가능 필드를 입력하면 허용한다")
    void validBookUpdateRequest() {

        BookUpdateRequest request = request("""
                {
                    "title": "Spring Boot 입문",
                    "author": "홍길동",
                    "publisher": "테스트 출판사",
                    "isbn": "9780000000019",
                    "category": "BACKEND",
                    "description": "교재 설명",
                    "price": 30000,
                    "imageUrl": "https://example.com/book.jpg"
                }
                """);

        assertValid(request);

        assertThat(request.hasUpdate()).isTrue();

        assertThat(request.isTitleProvided()).isTrue();
        assertThat(request.isAuthorProvided()).isTrue();
        assertThat(request.isPublisherProvided()).isTrue();
        assertThat(request.isIsbnProvided()).isTrue();
        assertThat(request.isCategoryProvided()).isTrue();
        assertThat(request.isDescriptionProvided()).isTrue();
        assertThat(request.isPriceProvided()).isTrue();
        assertThat(request.isImageUrlProvided()).isTrue();

        assertThat(request.getTitle())
                .isEqualTo("Spring Boot 입문");
        assertThat(request.getAuthor())
                .isEqualTo("홍길동");
        assertThat(request.getPublisher())
                .isEqualTo("테스트 출판사");
        assertThat(request.getIsbn())
                .isEqualTo("9780000000019");
        assertThat(request.getCategory())
                .isEqualTo("BACKEND");
        assertThat(request.getDescription())
                .isEqualTo("교재 설명");
        assertThat(request.getPrice())
                .isEqualTo(30000);
        assertThat(request.getImageUrl())
                .isEqualTo("https://example.com/book.jpg");
    }

    // 02. 가격만 부분 수정
    @Test
    @DisplayName("가격만 입력하면 가격 Provided만 true가 된다")
    void partialPriceUpdate() {

        BookUpdateRequest request = request("""
                {
                    "price": 30000
                }
                """);

        assertValid(request);

        assertThat(request.hasUpdate()).isTrue();
        assertThat(request.isPriceProvided()).isTrue();
        assertThat(request.getPrice()).isEqualTo(30000);

        assertThat(request.isTitleProvided()).isFalse();
        assertThat(request.isAuthorProvided()).isFalse();
        assertThat(request.isPublisherProvided()).isFalse();
        assertThat(request.isIsbnProvided()).isFalse();
        assertThat(request.isCategoryProvided()).isFalse();
        assertThat(request.isDescriptionProvided()).isFalse();
        assertThat(request.isImageUrlProvided()).isFalse();
    }

    // 03. 선택 입력값 명시적 null
    @Test
    @DisplayName("선택 입력값의 명시적 null은 삭제 요청으로 허용한다")
    void explicitNullOptionalFields() {

        BookUpdateRequest request = request("""
                {
                    "publisher": null,
                    "isbn": null,
                    "description": null,
                    "imageUrl": null
                }
                """);

        assertValid(request);

        assertThat(request.hasUpdate()).isTrue();

        assertThat(request.isPublisherProvided()).isTrue();
        assertThat(request.isIsbnProvided()).isTrue();
        assertThat(request.isDescriptionProvided()).isTrue();
        assertThat(request.isImageUrlProvided()).isTrue();

        assertThat(request.getPublisher()).isNull();
        assertThat(request.getIsbn()).isNull();
        assertThat(request.getDescription()).isNull();
        assertThat(request.getImageUrl()).isNull();

        assertThat(request.isTitleProvided()).isFalse();
        assertThat(request.isAuthorProvided()).isFalse();
        assertThat(request.isCategoryProvided()).isFalse();
        assertThat(request.isPriceProvided()).isFalse();
    }

    // 04. 생략과 명시적 null 구분
    @Test
    @DisplayName("생략된 필드와 명시적 null 필드를 구분한다")
    void distinguishesMissingAndNull() {

        BookUpdateRequest request = request("""
                {
                    "publisher": null
                }
                """);

        assertValid(request);

        assertThat(request.getPublisher()).isNull();
        assertThat(request.isPublisherProvided()).isTrue();

        assertThat(request.getDescription()).isNull();
        assertThat(request.isDescriptionProvided()).isFalse();
    }

    // 05. 선택 입력값 공백
    @ParameterizedTest
    @ValueSource(strings = {"", " ", "   "})
    @DisplayName("선택 입력값의 빈 문자열과 공백을 허용한다")
    void blankOptionalFields(String value) {

        BookUpdateRequest request = new BookUpdateRequest();

        request.setPublisher(value);
        request.setIsbn(value);
        request.setDescription(value);
        request.setImageUrl(value);

        assertValid(request);

        assertThat(request.isPublisherProvided()).isTrue();
        assertThat(request.isIsbnProvided()).isTrue();
        assertThat(request.isDescriptionProvided()).isTrue();
        assertThat(request.isImageUrlProvided()).isTrue();
    }

    // ------------------------------------------------------------------
    // 빈 요청 및 필수 입력값 검증
    // ------------------------------------------------------------------

    // 06. 빈 요청
    @Test
    @DisplayName("수정할 필드가 없는 빈 요청은 거부한다")
    void rejectsEmptyRequest() {

        BookUpdateRequest request = request("{}");

        assertThat(request.hasUpdate()).isFalse();

        Set<ConstraintViolation<BookUpdateRequest>> violations =
                validator.validate(request);

        assertThat(violations)
                .anyMatch(violation ->
                        violation.getPropertyPath()
                                .toString().isEmpty()
                        && violation.getMessage().equals(
                                "수정할 항목을 하나 이상 입력해야 합니다."
                        ));
    }

    // 07. 교재명 null 및 공백
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    @DisplayName("교재명 수정값이 null 또는 공백이면 거부한다")
    void invalidTitle(String title) {

        BookUpdateRequest request = new BookUpdateRequest();
        request.setTitle(title);

        assertInvalid(
                request,
                "title",
                "교재명은 비워 둘 수 없습니다."
        );
    }

    // 08. 저자 null 및 공백
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    @DisplayName("저자 수정값이 null 또는 공백이면 거부한다")
    void invalidAuthor(String author) {

        BookUpdateRequest request = new BookUpdateRequest();
        request.setAuthor(author);

        assertInvalid(
                request,
                "author",
                "저자는 비워 둘 수 없습니다."
        );
    }

    // 09. 카테고리 null 및 공백
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    @DisplayName("카테고리 수정값이 null 또는 공백이면 거부한다")
    void invalidCategory(String category) {

        BookUpdateRequest request = new BookUpdateRequest();
        request.setCategory(category);

        assertInvalid(
                request,
                "category",
                "카테고리는 비워 둘 수 없습니다."
        );
    }

    // 10. 가격 null
    @Test
    @DisplayName("가격 수정값이 null이면 거부한다")
    void nullPrice() {

        BookUpdateRequest request = request("""
                {
                    "price": null
                }
                """);

        assertThat(request.isPriceProvided()).isTrue();

        assertInvalid(
                request,
                "price",
                "가격은 비워 둘 수 없습니다."
        );
    }

    // 11. 음수 가격
    @Test
    @DisplayName("음수 가격은 거부한다")
    void negativePrice() {

        BookUpdateRequest request = request("""
                {
                    "price": -1
                }
                """);

        assertInvalid(
                request,
                "price",
                "가격은 0 이상이어야 합니다."
        );
    }

    // 12. 가격 0
    @Test
    @DisplayName("가격이 0이면 허용한다")
    void zeroPrice() {

        BookUpdateRequest request = request("""
                {
                    "price": 0
                }
                """);

        assertValid(request);
        assertThat(request.getPrice()).isZero();
    }

    // 13. 여러 필드의 검증 오류
    @Test
    @DisplayName("여러 필드가 잘못되면 각 필드의 검증 오류를 반환한다")
    void multipleInvalidFields() {

        BookUpdateRequest request = request("""
                {
                    "title": null,
                    "author": " ",
                    "category": "",
                    "price": null
                }
                """);

        assertThat(validator.validate(request))
                .extracting(violation ->
                        violation.getPropertyPath().toString())
                .containsExactlyInAnyOrder(
                        "title",
                        "author",
                        "category",
                        "price"
                );
    }

    // ------------------------------------------------------------------
    // 문자열 길이 검증
    // ------------------------------------------------------------------

    // 14. 최대 길이 경계값
    @Test
    @DisplayName("문자열 최대 길이의 경계값은 허용한다")
    void maximumLengthAllowed() {

        BookUpdateRequest request = new BookUpdateRequest();

        request.setTitle("가".repeat(200));
        request.setAuthor("가".repeat(100));
        request.setPublisher("가".repeat(100));
        request.setCategory("A".repeat(50));
        request.setDescription("가".repeat(4000));
        request.setImageUrl(
                "https://example.com/" + "a".repeat(480)
        );

        assertValid(request);
    }

    // 15. 교재명 길이 초과
    @Test
    @DisplayName("교재명 200자 초과는 거부한다")
    void titleTooLong() {

        BookUpdateRequest request = new BookUpdateRequest();
        request.setTitle("가".repeat(201));

        assertInvalid(request, "title");
    }

    // 16. 저자 길이 초과
    @Test
    @DisplayName("저자 100자 초과는 거부한다")
    void authorTooLong() {

        BookUpdateRequest request = new BookUpdateRequest();
        request.setAuthor("가".repeat(101));

        assertInvalid(request, "author");
    }

    // 17. 출판사 길이 초과
    @Test
    @DisplayName("출판사 100자 초과는 거부한다")
    void publisherTooLong() {

        BookUpdateRequest request = new BookUpdateRequest();
        request.setPublisher("가".repeat(101));

        assertInvalid(request, "publisher");
    }

    // 18. 카테고리 길이 초과
    @Test
    @DisplayName("카테고리 50자 초과는 거부한다")
    void categoryTooLong() {

        BookUpdateRequest request = new BookUpdateRequest();
        request.setCategory("A".repeat(51));

        assertInvalid(request, "category");
    }

    // 19. 설명 길이 초과
    @Test
    @DisplayName("설명 4000자 초과는 거부한다")
    void descriptionTooLong() {

        BookUpdateRequest request = new BookUpdateRequest();
        request.setDescription("가".repeat(4001));

        assertInvalid(request, "description");
    }

    // 20. 이미지 URL 길이 초과
    @Test
    @DisplayName("이미지 URL 500자 초과는 거부한다")
    void imageUrlTooLong() {

        BookUpdateRequest request = new BookUpdateRequest();

        request.setImageUrl(
                "https://example.com/" + "a".repeat(481)
        );

        assertInvalid(request, "imageUrl");
    }

    // ------------------------------------------------------------------
    // ISBN 및 이미지 URL 검증
    // ------------------------------------------------------------------

    // 21. 정상 ISBN
    @ParameterizedTest
    @ValueSource(strings = {
            "9780000000019",
            "9790000000001",
            " 9780000000019 "
    })
    @DisplayName("유효한 ISBN 수정값은 허용한다")
    void validIsbn(String isbn) {

        BookUpdateRequest request = new BookUpdateRequest();
        request.setIsbn(isbn);

        assertValid(request);
    }

    // 22. 잘못된 ISBN
    @ParameterizedTest
    @ValueSource(strings = {
            "9780000000010",
            "9770000000003",
            "978000000001",
            "97800000000190",
            "978000000001X",
            "978-0-00-000001-9"
    })
    @DisplayName("잘못된 ISBN 수정값은 거부한다")
    void invalidIsbn(String isbn) {

        BookUpdateRequest request = new BookUpdateRequest();
        request.setIsbn(isbn);

        assertInvalid(request, "isbn");
    }

    // 23. 정상 이미지 URL
    @ParameterizedTest
    @ValueSource(strings = {
            "https://example.com/book.jpg",
            "http://example.com/book.jpg?size=large",
            "HTTPS://EXAMPLE.COM/book.jpg",
            "http://localhost:8080/book.jpg",
            " https://example.com/book.jpg "
    })
    @DisplayName("유효한 이미지 URL 수정값은 허용한다")
    void validImageUrl(String imageUrl) {

        BookUpdateRequest request = new BookUpdateRequest();
        request.setImageUrl(imageUrl);

        assertValid(request);
    }

    // 24. 잘못된 이미지 URL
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
    @DisplayName("잘못된 이미지 URL 수정값은 거부한다")
    void invalidImageUrl(String imageUrl) {

        BookUpdateRequest request = new BookUpdateRequest();
        request.setImageUrl(imageUrl);

        assertInvalid(request, "imageUrl");
    }

    // ------------------------------------------------------------------
    // 수정 불가 필드 및 JSON 검증
    // ------------------------------------------------------------------

    // 25. 수정 불가 필드
    @ParameterizedTest
    @ValueSource(strings = {
            "stockQuantity",
            "status",
            "bookId",
            "id",
            "version",
            "createdAt",
            "updatedAt",
            "unknownField"
    })
    @DisplayName("수정할 수 없는 필드가 포함되면 거부한다")
    void rejectsUnknownFields(String fieldName) {

        String json = """
                {
                    "%s": "value"
                }
                """.formatted(fieldName);

        assertRejectedField(json, fieldName);
    }

    // 26. 내부 Provided 플래그 입력 차단
    @ParameterizedTest
    @ValueSource(strings = {
            "titleProvided",
            "authorProvided",
            "publisherProvided",
            "isbnProvided",
            "categoryProvided",
            "descriptionProvided",
            "priceProvided",
            "imageUrlProvided",
            "hasUpdate"
    })
    @DisplayName("내부 수정 여부 플래그를 직접 입력하면 거부한다")
    void rejectsInternalFlags(String fieldName) {

        String json = """
                {
                    "%s": true
                }
                """.formatted(fieldName);

        assertRejectedField(json, fieldName);
    }

    // 27. 정상 필드와 수정 불가 필드 혼합
    @Test
    @DisplayName("정상 필드와 수정 불가 필드가 함께 있어도 거부한다")
    void rejectsMixedFields() {

        assertRejectedField("""
                {
                    "price": 30000,
                    "stockQuantity": 5
                }
                """, "stockQuantity");
    }

    // 28. 잘못된 가격 타입
    @Test
    @DisplayName("숫자로 변환할 수 없는 가격은 거부한다")
    void rejectsInvalidPriceType() {

        assertThatThrownBy(() -> request("""
                {
                    "price": "abc"
                }
                """))
                .isInstanceOf(JacksonException.class);
    }

    // 29. 잘못된 JSON
    @Test
    @DisplayName("잘못된 JSON 형식은 거부한다")
    void rejectsMalformedJson() {

        assertThatThrownBy(() ->
                request("{\"price\":")
        ).isInstanceOf(JacksonException.class);
    }

    // ------------------------------------------------------------------
    // 추가 경계값 및 타입 검증
    // ------------------------------------------------------------------

    // 30. Integer 범위 초과
    @Test
    @DisplayName("Integer 범위를 초과하는 가격은 거부한다")
    void rejectsOverflowPrice() {

        assertThatThrownBy(() -> request("""
                {
                    "price": 99999999999
                }
                """))
                .isInstanceOf(JacksonException.class);
    }

    // 31. 문자열 필드의 객체 및 배열 입력
    @ParameterizedTest
    @ValueSource(strings = {
            "{\"title\": {\"a\": 1}}",
            "{\"title\": []}"
    })
    @DisplayName("교재명에 객체 또는 배열을 입력하면 거부한다")
    void rejectsInvalidTitleType(String json) {

        assertThatThrownBy(() -> request(json))
                .isInstanceOf(JacksonException.class);
    }

    // 32. 필드 제약 및 클래스 제약 중복 위반
    @Test
    @DisplayName("교재명이 공백이면서 최대 길이를 초과하면 두 위반을 반환한다")
    void rejectsBlankAndTooLongTitle() {

        BookUpdateRequest request = new BookUpdateRequest();
        request.setTitle(" ".repeat(201));

        Set<ConstraintViolation<BookUpdateRequest>> violations =
                validator.validate(request);

        assertThat(violations).hasSize(2);

        assertThat(violations)
                .extracting(violation ->
                        violation.getPropertyPath().toString())
                .containsExactly("title", "title");

        assertThat(violations)
                .extracting(ConstraintViolation::getMessage)
                .containsExactlyInAnyOrder(
                        "교재명은 200자 이하여야 합니다.",
                        "교재명은 비워 둘 수 없습니다."
                );
    }
}