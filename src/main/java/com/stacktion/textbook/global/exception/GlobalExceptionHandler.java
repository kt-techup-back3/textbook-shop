package com.stacktion.textbook.global.exception;

import org.apache.tomcat.util.http.InvalidParameterException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingPathVariableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.stacktion.textbook.global.response.ApiResponse;
import com.stacktion.textbook.global.response.ApiResponse.ErrorDetail;

/**
 * 어디서 예외가 나든 여기서 잡아서 ApiResponse 모양으로 바꿔 줍니다.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 우리가 직접 던진 예외: throw new CustomException(ErrorCode.XXX) */
    @ExceptionHandler(CustomException.class)
    public ResponseEntity<ApiResponse<ErrorDetail>> handleCustom(CustomException e) {
        return toResponse(e.getErrorCode(), e.getErrorCode().getMessage());
    }

    /** @Valid 검증 실패 (예: 이메일 형식이 틀림) */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<ErrorDetail>> handleValidation(MethodArgumentNotValidException e) {
        FieldError fieldError = e.getBindingResult().getFieldError();
        String message = (fieldError != null)
                ? fieldError.getField() + ": " + fieldError.getDefaultMessage()
                : ErrorCode.INVALID_INPUT.getMessage();
        return toResponse(ErrorCode.INVALID_INPUT, message);
    }

    /** 요청 본문(JSON)을 읽을 수 없음, 주소의 숫자 자리에 문자가 들어옴 */
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiResponse<ErrorDetail>> handleBadRequest(Exception e) {
        return toResponse(ErrorCode.INVALID_INPUT, ErrorCode.INVALID_INPUT.getMessage());
    }

    /** 낙관적 락 충돌 (@Version): 다른 요청이 먼저 수정함 */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ApiResponse<ErrorDetail>> handleOptimisticLock(OptimisticLockingFailureException e) {
        log.warn("낙관적 락 충돌: {}", e.getMessage());
        return toResponse(ErrorCode.CONCURRENT_UPDATE, ErrorCode.CONCURRENT_UPDATE.getMessage());
    }

    /**
     * 비관적 락 대기 실패: 주문이 몰려 정해진 시간(3초) 안에 재고 락을 잡지 못함, 또는 데드락
     * (MySQL 락 대기 시간 초과는 CannotAcquireLockException 으로 오는데, 이 예외의 부모 클래스예요)
     * → 500(서버 오류) 대신 409 + "다시 시도해 주세요" 로 알려줘요
     */
    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<ApiResponse<ErrorDetail>> handlePessimisticLock(PessimisticLockingFailureException e) {
        log.warn("비관적 락 대기 실패(시간 초과 또는 데드락): {}", e.getMessage());
        return toResponse(ErrorCode.CONCURRENT_UPDATE, ErrorCode.CONCURRENT_UPDATE.getMessage());
    }

    /** 존재하지 않는 URL 요청 */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<ErrorDetail>> handleAbsentUrl(NoResourceFoundException e) {
        return toResponse(ErrorCode.RESOURCE_NOT_FOUND, ErrorCode.RESOURCE_NOT_FOUND.getMessage());
    }

    /** 필수 파라미터 누락 */
    // TODO(에러코드): 지금은 INVALID_INPUT으로 임시 처리. 필요하다면 ErrorCode 신설
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiResponse<ErrorDetail>> handleMissingParameter(MissingServletRequestParameterException e) {
        return toResponse(ErrorCode.INVALID_INPUT, ErrorCode.INVALID_INPUT.getMessage());
    }

    /** multipart 요청 처리 중 발생한 오류 */
    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<ApiResponse<ErrorDetail>> handleMultipartException(MultipartException e) {
        return toResponse(ErrorCode.INVALID_INPUT, ErrorCode.INVALID_INPUT.getMessage());
    }

    /** 지원하지 않거나 잘못된 응답 미디어 타입 요청 */
    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public ResponseEntity<ApiResponse<ErrorDetail>> handleMediaTypeNotAcceptable(
            HttpMediaTypeNotAcceptableException e) {
        return toResponse(ErrorCode.NOT_ACCEPTABLE, ErrorCode.NOT_ACCEPTABLE.getMessage());
    }

    /** 지원하지 않는 HTTP 메서드 요청 (예: GET만 되는 주소에 POST) */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<ErrorDetail>> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        return toResponse(ErrorCode.METHOD_NOT_ALLOWED, ErrorCode.METHOD_NOT_ALLOWED.getMessage());
    }

    /** 서버가 받을 수 없는 요청 형식 */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiResponse<ErrorDetail>> handleTypeNotSupported(HttpMediaTypeNotSupportedException e) {
        return toResponse(ErrorCode.UNSUPPORTED_MEDIA_TYPE, ErrorCode.UNSUPPORTED_MEDIA_TYPE.getMessage());
    }

    /** 경로 변수 누락 및 타입 변환 후 null 처리 */
    @ExceptionHandler(MissingPathVariableException.class)
    public ResponseEntity<ApiResponse<ErrorDetail>> handleMissingPathVariable(MissingPathVariableException e) {

        // 경로 변수가 타입 변환 후 null이 된 경우
        if (e.isMissingAfterConversion()) {
            return toResponse(ErrorCode.INVALID_INPUT, ErrorCode.INVALID_INPUT.getMessage());
        }

        log.error("PathVariable 바인딩 오류", e);
        return toResponse(ErrorCode.INTERNAL_SERVER_ERROR, ErrorCode.INTERNAL_SERVER_ERROR.getMessage());
    }

    /** 잘못된 HTTP 요청 파라미터 (4xx는 400 INVALID_INPUT, 그 외는 500) */
    @ExceptionHandler(InvalidParameterException.class)
    public ResponseEntity<ApiResponse<ErrorDetail>> handleInvalidParameter(InvalidParameterException e) {

        if (HttpStatusCode.valueOf(e.getErrorCode()).is4xxClientError()) {
            return toResponse(ErrorCode.INVALID_INPUT, ErrorCode.INVALID_INPUT.getMessage());
        }

        log.error("잘못된 HTTP 요청 파라미터 처리 ", e);
        return toResponse(ErrorCode.INTERNAL_SERVER_ERROR, ErrorCode.INTERNAL_SERVER_ERROR.getMessage());
    }

    /** 메서드 파라미터 검증 실패 (요청 값 오류는 400, 반환값 오류는 500) */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiResponse<ErrorDetail>> handleMethodValidation(HandlerMethodValidationException e) {

        if (e.getStatusCode().is4xxClientError()) {
            return toResponse(ErrorCode.INVALID_INPUT, ErrorCode.INVALID_INPUT.getMessage());
        }

        log.error("반환값 검증 실패", e);
        return toResponse(ErrorCode.INTERNAL_SERVER_ERROR, ErrorCode.INTERNAL_SERVER_ERROR.getMessage());
    }


    /** 그 밖의 예상하지 못한 에러 */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<ErrorDetail>> handleUnknown(Exception e) {
        log.error("처리되지 않은 예외", e);
        return toResponse(ErrorCode.INTERNAL_SERVER_ERROR, ErrorCode.INTERNAL_SERVER_ERROR.getMessage());
    }

    private ResponseEntity<ApiResponse<ErrorDetail>> toResponse(ErrorCode errorCode, String message) {
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ApiResponse.fail(errorCode.name(), message));
    }
}
