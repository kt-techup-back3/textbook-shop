
package com.stacktion.textbook.book.validation;

import com.stacktion.textbook.book.dto.BookUpdateRequest;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class BookUpdateValidator
        implements ConstraintValidator<ValidBookUpdate, BookUpdateRequest> {

    @Override
    public boolean isValid(
            BookUpdateRequest request,
            ConstraintValidatorContext context
    ) {

        if (request == null) {
            return true;
        }

        context.disableDefaultConstraintViolation();

        boolean valid = true;

        // 수정할 항목이 없는 요청 차단
        if (!request.hasUpdate()) {
            context.buildConstraintViolationWithTemplate(
                    "수정할 항목을 하나 이상 입력해야 합니다."
            ).addConstraintViolation();

            return false;
        }

        // 필수 문자열은 수정 요청에 포함된 경우에만 검증
        if (request.isTitleProvided()
                && isBlank(request.getTitle())) {

            addViolation(context, "title",
                    "교재명은 비워 둘 수 없습니다.");

            valid = false;
        }

        if (request.isAuthorProvided()
                && isBlank(request.getAuthor())) {

            addViolation(context, "author",
                    "저자는 비워 둘 수 없습니다.");

            valid = false;
        }

        if (request.isCategoryProvided()
                && isBlank(request.getCategory())) {

            addViolation(context, "category",
                    "카테고리는 비워 둘 수 없습니다.");

            valid = false;
        }

        if (request.isPriceProvided()
                && request.getPrice() == null) {

            addViolation(context, "price",
                    "가격은 비워 둘 수 없습니다.");

            valid = false;
        }

        return valid;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    // 실제 요청 필드에 검증 오류 연결
    private void addViolation(
            ConstraintValidatorContext context,
            String field,
            String message
    ) {

        context.buildConstraintViolationWithTemplate(message)
                .addPropertyNode(field)
                .addConstraintViolation();
    }
}
