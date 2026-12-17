package com.stacktion.textbook.global.exception;

import static org.assertj.core.api.Assertions.assertThat;

import com.stacktion.textbook.global.response.ApiResponse;
import com.stacktion.textbook.global.response.ApiResponse.ErrorDetail;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * 락 대기 시간(3초)이 넘어서 실패했을 때, 사용자에게 500(서버 오류)이 아니라
 * 409 + "다시 시도해 주세요" 로 알려주는지 확인해요.
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    @DisplayName("⏱ 락 대기 시간 초과(CannotAcquireLockException) → 409 CONCURRENT_UPDATE")
    void lockTimeout_returns409() {
        // MySQL 이 "락 대기 시간 초과(1205)" 를 알리면 스프링은 이 예외로 바꿔서 던져요
        CannotAcquireLockException e = new CannotAcquireLockException("Lock wait timeout exceeded");

        ResponseEntity<ApiResponse<ErrorDetail>> response = handler.handlePessimisticLock(e);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().success()).isFalse();
        assertThat(response.getBody().data().code()).isEqualTo("CONCURRENT_UPDATE");
        assertThat(response.getBody().message()).isEqualTo(ErrorCode.CONCURRENT_UPDATE.getMessage());
    }
}
