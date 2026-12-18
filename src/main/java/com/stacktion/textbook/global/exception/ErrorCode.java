package com.stacktion.textbook.global.exception;

import org.springframework.http.HttpStatus;

/**
 * 팀 공통 에러 코드 목록입니다.
 * 새 에러 코드가 필요하면 부팀장에게 요청해 주세요.
 */
public enum ErrorCode {

    // 공통
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값이 올바르지 않습니다."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "접근 권한이 없습니다."),
    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 내부 오류가 발생했습니다."),
    CONCURRENT_UPDATE(HttpStatus.CONFLICT, "다른 요청과 동시에 수정되어 처리하지 못했습니다. 다시 시도해 주세요."),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND,"존재하지 않는 URL입니다."),
    NOT_ACCEPTABLE(HttpStatus.NOT_ACCEPTABLE, "요구하는 응답 형식을 처리할 수 없습니다."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 HTTP Method입니다."),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "지원하지 않는 요청 형식입니다."),

    // 회원
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."),
    DUPLICATE_EMAIL(HttpStatus.CONFLICT, "이미 사용 중인 이메일입니다."),
    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다."),

    // 교재·리뷰
    BOOK_NOT_FOUND(HttpStatus.NOT_FOUND, "교재를 찾을 수 없습니다."),
    COURSE_NOT_FOUND(HttpStatus.NOT_FOUND, "과정을 찾을 수 없습니다."),
    REVIEW_NOT_FOUND(HttpStatus.NOT_FOUND, "리뷰를 찾을 수 없습니다."),
    PURCHASE_REQUIRED(HttpStatus.FORBIDDEN, "구입한 교재만 리뷰를 작성할 수 있습니다."),
    DUPLICATE_REVIEW(HttpStatus.CONFLICT, "이미 리뷰를 작성한 주문 상품입니다."),

    // 장바구니
    CART_ITEM_NOT_FOUND(HttpStatus.NOT_FOUND, "장바구니 상품을 찾을 수 없습니다."),
    // 장바구니 담기·주문 생성 공용 (교재당 최대 10권)
    CART_QUANTITY_EXCEEDED(HttpStatus.BAD_REQUEST, "교재당 최대 10권까지 담거나 주문할 수 있습니다."),

    //// 품절(SOLD_OUT) 또는 판매중지(INACTIVE) 상태의 교재 요청 시 상태 충돌(409)
    BOOK_NOT_ON_SALE(HttpStatus.CONFLICT, "판매 중인 교재가 아닙니다."),

    // 주문·결제
    ORDER_NOT_FOUND(HttpStatus.NOT_FOUND, "주문을 찾을 수 없습니다."),
    OUT_OF_STOCK(HttpStatus.CONFLICT, "재고가 부족합니다."),
    INVALID_ORDER_STATUS(HttpStatus.CONFLICT, "현재 주문 상태에서는 처리할 수 없습니다."),
    PAYMENT_FAILED(HttpStatus.PAYMENT_REQUIRED, "결제에 실패했습니다."),
    PAYMENT_AMOUNT_MISMATCH(HttpStatus.PAYMENT_REQUIRED, "결제 금액이 주문 금액과 일치하지 않습니다."),

	// 관리자 교재
    DUPLICATE_ISBN(HttpStatus.CONFLICT, "이미 등록된 ISBN입니다."),
	INVALID_STOCK_STATUS(HttpStatus.BAD_REQUEST, "재고와 판매 상태가 일치하지 않습니다.");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getMessage() {
        return message;
    }
}
