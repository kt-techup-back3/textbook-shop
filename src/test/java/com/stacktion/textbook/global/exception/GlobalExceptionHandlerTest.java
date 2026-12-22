package com.stacktion.textbook.global.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;

import org.apache.tomcat.util.http.InvalidParameterException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.method.MethodValidationResult;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingPathVariableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.stacktion.textbook.global.response.ApiResponse;
import com.stacktion.textbook.global.response.ApiResponse.ErrorDetail;

/**
 * 공통 예외 처리가 예외마다 알맞은 상태 코드와 ErrorCode로 응답하는지 확인
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    // MethodParameter를 만들기 위한 가짜 메서드 (호출 X)
    private void dummy(Long bookId) {
    }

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

    @Test
    @DisplayName("존재하지 않는 URL 요청(NoResourceFoundException) -> 404 RESOURCE_NOT_FOUND")
    void noResourceFound404() {
        NoResourceFoundException e = new NoResourceFoundException(HttpMethod.GET, "/api/unKnown", "/api/unKnown");

        ResponseEntity<ApiResponse<ErrorDetail>> response = handler.handleAbsentUrl(e);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().success()).isFalse();
        assertThat(response.getBody().data().code()).isEqualTo("RESOURCE_NOT_FOUND");
        assertThat(response.getBody().message()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND.getMessage());
    }

    @Test
    @DisplayName("필수 파라미터 누락(MissingServletRequestParameterException) -> 400 INVALID_INPUT")
    void missingParameter400() {
        MissingServletRequestParameterException e = new MissingServletRequestParameterException("bookIds",
                "List<Long>");

        ResponseEntity<ApiResponse<ErrorDetail>> response = handler.handleMissingParameter(e);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().success()).isFalse();
        assertThat(response.getBody().data().code()).isEqualTo("INVALID_INPUT");
        assertThat(response.getBody().message()).isEqualTo(ErrorCode.INVALID_INPUT.getMessage());
    }

    @Test
    @DisplayName("multipart 요청 처리 중 발생한 오류(MultipartException) -> 400 INVALID_INPUT")
    void multipartException400() {
        MultipartException e = new MultipartException("테스트용 메시지");

        ResponseEntity<ApiResponse<ErrorDetail>> response = handler.handleMultipartException(e);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().success()).isFalse();
        assertThat(response.getBody().data().code()).isEqualTo("INVALID_INPUT");
        assertThat(response.getBody().message()).isEqualTo(ErrorCode.INVALID_INPUT.getMessage());
    }

    @Test
    @DisplayName("지원하지 않거나 잘못된 응답 미디어 타입 요청(HttpMediaTypeNotAcceptableException) -> 406 NOT_ACCEPTABLE")
    void mediaTypeNotAcceptable406() {
        HttpMediaTypeNotAcceptableException e = new HttpMediaTypeNotAcceptableException("테스트용 메시지");

        ResponseEntity<ApiResponse<ErrorDetail>> response = handler.handleMediaTypeNotAcceptable(e);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_ACCEPTABLE);
        assertThat(response.getBody().success()).isFalse();
        assertThat(response.getBody().data().code()).isEqualTo("NOT_ACCEPTABLE");
        assertThat(response.getBody().message()).isEqualTo(ErrorCode.NOT_ACCEPTABLE.getMessage());
    }

    @Test
    @DisplayName("지원하지 않는 HTTP Method(HttpRequestMethodNotSupportedException) -> 405 METHOD_NOT_ALLOWED")
    void httpRequestMethodNotSupported405() {
        HttpRequestMethodNotSupportedException e = new HttpRequestMethodNotSupportedException("PATCH");

        ResponseEntity<ApiResponse<ErrorDetail>> response = handler.handleMethodNotSupported(e);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(response.getBody().success()).isFalse();
        assertThat(response.getBody().data().code()).isEqualTo("METHOD_NOT_ALLOWED");
        assertThat(response.getBody().message()).isEqualTo(ErrorCode.METHOD_NOT_ALLOWED.getMessage());
    }

    @Test
    @DisplayName("서버가 받을 수 없는 요청 형식(HttpMediaTypeNotSupportedException) -> 415 UNSUPPORTED_MEDIA_TYPE")
    void typeNotSupported415() {
        HttpMediaTypeNotSupportedException e = new HttpMediaTypeNotSupportedException("테스트용 메시지");

        ResponseEntity<ApiResponse<ErrorDetail>> response = handler.handleTypeNotSupported(e);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        assertThat(response.getBody().success()).isFalse();
        assertThat(response.getBody().data().code()).isEqualTo("UNSUPPORTED_MEDIA_TYPE");
        assertThat(response.getBody().message()).isEqualTo(ErrorCode.UNSUPPORTED_MEDIA_TYPE.getMessage());
    }

    @Test
    @DisplayName("경로 변수 누락 및 타입 변환 후 null 처리(MissingPathVariableException) 1 -> 400 INVALID_INPUT")
    void missingPathVariable400() throws Exception {

        Method method = getClass().getDeclaredMethod("dummy", Long.class);

        MethodParameter param = new MethodParameter(method, 0);

        MissingPathVariableException e = new MissingPathVariableException("bookId", param, true);

        ResponseEntity<ApiResponse<ErrorDetail>> response = handler.handleMissingPathVariable(e);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().success()).isFalse();
        assertThat(response.getBody().data().code()).isEqualTo("INVALID_INPUT");
        assertThat(response.getBody().message()).isEqualTo(ErrorCode.INVALID_INPUT.getMessage());
    }

    @Test
    @DisplayName("경로 변수 누락 및 타입 변환 후 null 처리(MissingPathVariableException) 2 -> 500 INTERNAL_SERVER_ERROR")
    void missingPathVariable500() throws Exception {

        Method method = getClass().getDeclaredMethod("dummy", Long.class);

        MethodParameter param = new MethodParameter(method, 0);

        MissingPathVariableException e = new MissingPathVariableException("bookId", param, false);

        ResponseEntity<ApiResponse<ErrorDetail>> response = handler.handleMissingPathVariable(e);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().success()).isFalse();
        assertThat(response.getBody().data().code()).isEqualTo("INTERNAL_SERVER_ERROR");
        assertThat(response.getBody().message()).isEqualTo(ErrorCode.INTERNAL_SERVER_ERROR.getMessage());
    }

    @Test
    @DisplayName("잘못된 HTTP 요청 파라미터 처리(InvalidParameterException) 1 -> 400 INVALID_INPUT")
    void invalidParameter400() {

        InvalidParameterException e = new InvalidParameterException("테스트용 메시지");

        ResponseEntity<ApiResponse<ErrorDetail>> response = handler.handleInvalidParameter(e);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().success()).isFalse();
        assertThat(response.getBody().data().code()).isEqualTo("INVALID_INPUT");
        assertThat(response.getBody().message()).isEqualTo(ErrorCode.INVALID_INPUT.getMessage());
    }

    @Test
    @DisplayName("잘못된 HTTP 요청 파라미터 처리(InvalidParameterException) 2 요청 본문 크기 초과(413) -> 400 INVALID_INPUT")
    void invalidParameterTooLarge400() {

        InvalidParameterException e = new InvalidParameterException("테스트용 메시지", 413);

        ResponseEntity<ApiResponse<ErrorDetail>> response = handler.handleInvalidParameter(e);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().success()).isFalse();
        assertThat(response.getBody().data().code()).isEqualTo("INVALID_INPUT");
        assertThat(response.getBody().message()).isEqualTo(ErrorCode.INVALID_INPUT.getMessage());
    }

    @Test
    @DisplayName("잘못된 HTTP 요청 파라미터 처리(InvalidParameterException) 3 -> 500 INTERNAL_SERVER_ERROR")
    void invalidParameter500() {

        InvalidParameterException e = new InvalidParameterException("테스트용 메시지", 500);

        ResponseEntity<ApiResponse<ErrorDetail>> response = handler.handleInvalidParameter(e);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().success()).isFalse();
        assertThat(response.getBody().data().code()).isEqualTo("INTERNAL_SERVER_ERROR");
        assertThat(response.getBody().message()).isEqualTo(ErrorCode.INTERNAL_SERVER_ERROR.getMessage());
    }

    @Test
    @DisplayName("리스트 요청 본문 검증 실패(HandlerMethodValidationException) 1 -> 400 INVALID_INPUT")
    void methodValidation400() {

        MethodValidationResult result = mock(MethodValidationResult.class);
        when(result.isForReturnValue()).thenReturn(false);

        HandlerMethodValidationException e = new HandlerMethodValidationException(result);

        ResponseEntity<ApiResponse<ErrorDetail>> response = handler.handleMethodValidation(e);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().success()).isFalse();
        assertThat(response.getBody().data().code()).isEqualTo("INVALID_INPUT");
        assertThat(response.getBody().message()).isEqualTo(ErrorCode.INVALID_INPUT.getMessage());
    }

    @Test
    @DisplayName("리스트 요청 본문 검증 실패(HandlerMethodValidationException) 2 -> 500 INTERNAL_SERVER_ERROR")
    void methodValidation500() {

        MethodValidationResult result = mock(MethodValidationResult.class);
        when(result.isForReturnValue()).thenReturn(true);

        HandlerMethodValidationException e = new HandlerMethodValidationException(result);

        ResponseEntity<ApiResponse<ErrorDetail>> response = handler.handleMethodValidation(e);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().success()).isFalse();
        assertThat(response.getBody().data().code()).isEqualTo("INTERNAL_SERVER_ERROR");
        assertThat(response.getBody().message()).isEqualTo(ErrorCode.INTERNAL_SERVER_ERROR.getMessage());
    }

    @Test
    @DisplayName("그 밖의 예상하지 못한 에러(Exception) -> 500 INTERNAL_SERVER_ERROR")
    void otherException500() {

        Exception e = new Exception();

        ResponseEntity<ApiResponse<ErrorDetail>> response = handler.handleUnknown(e);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().success()).isFalse();
        assertThat(response.getBody().data().code()).isEqualTo("INTERNAL_SERVER_ERROR");
        assertThat(response.getBody().message()).isEqualTo(ErrorCode.INTERNAL_SERVER_ERROR.getMessage());
    }
}
