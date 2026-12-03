package com.stacktion.textbook.global.exception;

/**
 * 우리 팀 공통 예외입니다.
 * 사용 예) throw new CustomException(ErrorCode.BOOK_NOT_FOUND);
 */
public class CustomException extends RuntimeException {

    private final ErrorCode errorCode;

    public CustomException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
