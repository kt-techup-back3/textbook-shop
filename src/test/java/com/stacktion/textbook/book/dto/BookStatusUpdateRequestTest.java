package com.stacktion.textbook.book.dto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.stacktion.textbook.book.entity.Book;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

class BookStatusUpdateRequestTest {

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

    @ParameterizedTest
    @EnumSource(Book.Status.class)
    @DisplayName("01. 판매 상태가 입력되면 DTO 검증을 통과한다")
    void acceptsStatus(Book.Status status) {

        BookStatusUpdateRequest request =
                new BookStatusUpdateRequest(status);

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    @DisplayName("02. 판매 상태가 null이면 검증에 실패한다")
    void rejectsNullStatus() {

        BookStatusUpdateRequest request =
                new BookStatusUpdateRequest(null);

        var violations = validator.validate(request);

        assertThat(violations).hasSize(1);

        var violation = violations.iterator().next();

        assertThat(violation.getPropertyPath().toString())
                .isEqualTo("status");

        assertThat(violation.getMessage())
                .isEqualTo("판매 상태는 필수입니다.");
    }
}