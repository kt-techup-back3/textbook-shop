package com.stacktion.textbook.book.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import com.stacktion.textbook.book.entity.Book;

import jakarta.validation.constraints.NotNull;

public record BookStatusUpdateRequest(

        @NotNull(message = "판매 상태는 필수입니다.")
        Book.Status status

) {

    // 문자열 형태의 판매 상태만 허용
    @JsonCreator(mode = JsonCreator.Mode.PROPERTIES)
    public static BookStatusUpdateRequest fromJson(
            @JsonProperty("status") Object value) {

        // 누락 및 null은 Bean Validation에서 검증
        if (value == null) {
            return new BookStatusUpdateRequest(null);
        }

        // 숫자, boolean, 배열, 객체 입력 거부
        if (!(value instanceof String statusValue)) {
            throw new IllegalArgumentException(
                    "판매 상태는 문자열이어야 합니다.");
        }

        // 정의된 Enum 이름만 허용
        return new BookStatusUpdateRequest(
                Book.Status.valueOf(statusValue));
    }

    // 판매 상태 외 필드 수정 방지
    @JsonAnySetter
    public void rejectUnknownField(String name, Object value) {

        throw new IllegalArgumentException(
                "수정할 수 없는 필드입니다: " + name);
    }
}