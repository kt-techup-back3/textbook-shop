package com.stacktion.textbook.book.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.net.URI;
import java.net.URISyntaxException;

public class HttpUrlValidator
        implements ConstraintValidator<HttpUrl, String> {

    @Override
    public boolean isValid(
            String value,
            ConstraintValidatorContext context) {

        // 이미지 URL은 선택 입력값
        if (value == null || value.isBlank()) {
            return true;
        }

        String url = value.strip();

        try {
            URI uri = new URI(url);

            String scheme = uri.getScheme();

            // HTTP 또는 HTTPS 프로토콜 검증
            if (!"http".equalsIgnoreCase(scheme)
                    && !"https".equalsIgnoreCase(scheme)) {
                return false;
            }

            // 절대 URL 및 호스트 존재 여부 검증
            return uri.isAbsolute()
                    && uri.getHost() != null
                    && !uri.getHost().isBlank();

        } catch (URISyntaxException e) {
            return false;
        }
    }
}