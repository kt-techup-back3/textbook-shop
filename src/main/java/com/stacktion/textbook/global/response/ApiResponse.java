package com.stacktion.textbook.global.response;

/**
 * 모든 API 응답을 이 모양으로 통일합니다.
 * <pre>
 * 성공: { "success": true,  "data": {...},              "message": null }
 * 실패: { "success": false, "data": { "code": "..." }, "message": "에러 설명" }
 * </pre>
 * 사용 예) return ApiResponse.ok(bookResponse);
 */
public record ApiResponse<T>(boolean success, T data, String message) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, data, null);
    }

    public static <T> ApiResponse<T> ok(T data, String message) {
        return new ApiResponse<>(true, data, message);
    }

    public static ApiResponse<Void> ok() {
        return new ApiResponse<>(true, null, null);
    }

    public static ApiResponse<ErrorDetail> fail(String code, String message) {
        return new ApiResponse<>(false, new ErrorDetail(code), message);
    }

    /** 실패했을 때 data 자리에 들어가는 에러 코드 */
    public record ErrorDetail(String code) {
    }
}
