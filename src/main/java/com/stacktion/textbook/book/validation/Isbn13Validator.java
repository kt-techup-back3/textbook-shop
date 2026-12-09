package com.stacktion.textbook.book.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class Isbn13Validator
        implements ConstraintValidator<Isbn13, String> {

    @Override
    public boolean isValid(
            String value,
            ConstraintValidatorContext context) {

        // ISBN은 선택 입력값
        if (value == null || value.isBlank()) {
            return true;
        }

        String isbn = value.strip();

        // ISBN-13 접두사 및 숫자 13자리 검증
        if (!isbn.matches("(978|979)[0-9]{10}")) {
            return false;
        }

        // 앞 12자리의 가중치 합 계산
        int sum = 0;

        for (int i = 0; i < 12; i++) {
            int digit = isbn.charAt(i) - '0';
            int weight = i % 2 == 0 ? 1 : 3;

            sum += digit * weight;
        }

        // 체크디지트 계산
        int checkDigit = (10 - sum % 10) % 10;

        return checkDigit == isbn.charAt(12) - '0';
    }
}