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
 * 장바구니 항목 ID를 받는 회원 API용 공통 오류 응답: 403 남의 항목, 404 없는 항목.
 * - 401은 @LoginRequiredErrors 를 같이 붙인다.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ApiResponses({
        @ApiResponse(responseCode = "403", description = "다른 회원의 장바구니 항목",
                content = @Content(mediaType = "application/json",
                        examples = @ExampleObject(name = "남의 항목", value = SwaggerExamples.FORBIDDEN))),
        @ApiResponse(responseCode = "404", description = "없는 장바구니 항목",
                content = @Content(mediaType = "application/json",
                        examples = @ExampleObject(name = "없는 항목", value = SwaggerExamples.CART_ITEM_NOT_FOUND)))
})
public @interface CartItemOwnerErrors {

}
