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
 * 관리자 API(/api/admin/**)용 공통 오류 응답: 401 로그인 필요, 403 관리자 권한 필요.
 * - 인터페이스 메서드에 붙이고, 인터페이스의 @ApiResponses에는 401·403을 쓰지 않는다. (같은 코드를 두 곳에 쓰면 Swagger에서 설명·예시가 섞임)
 * - @LoginRequiredErrors와 같이 붙이지 않는다.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ApiResponses({
        @ApiResponse(responseCode = "401", description = "로그인 필요",
                content = @Content(mediaType = "application/json",
                        examples = @ExampleObject(value = SwaggerExamples.UNAUTHORIZED))),
        @ApiResponse(responseCode = "403", description = "관리자 권한 필요",
                content = @Content(mediaType = "application/json",
                        examples = @ExampleObject(value = SwaggerExamples.FORBIDDEN)))
})
public @interface AdminOnlyErrors {
}

