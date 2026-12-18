package com.stacktion.textbook.global.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

/**
 * 로그인이 필요한 회원 API용 공통 오류 응답: 401 로그인 필요.
 * - 남의 자원 접근(403 FORBIDDEN), PURCHASE_REQUIRED 같은 서비스 403은 인터페이스에 직접 쓴다.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ApiResponses({
        @ApiResponse(responseCode = "401", description = "로그인 필요",
                content = @Content(mediaType = "application/json",
                        examples = @ExampleObject(value = SwaggerExamples.UNAUTHORIZED)))
})
public @interface LoginRequiredErrors {
}
