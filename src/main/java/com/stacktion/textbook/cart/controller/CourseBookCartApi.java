package com.stacktion.textbook.cart.controller;

import com.stacktion.textbook.cart.dto.CourseBookCartResponse;
import com.stacktion.textbook.global.config.LoginRequiredErrors;
import com.stacktion.textbook.global.config.SwaggerExamples;
import com.stacktion.textbook.global.response.ApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

public interface CourseBookCartApi {

    String COURSE_NOT_FOUND = """
            {
                "success": false,
                "data": {
                  "code": "COURSE_NOT_FOUND"
                        },
            "message": "과정을 찾을 수 없습니다."
            }
          """;

    String MEMBER_NOT_FOUND = """
            {
                "success": false,
                "data": {
                  "code": "MEMBER_NOT_FOUND"
                        },
            "message": "회원을 찾을 수 없습니다."
            }
          """;

    @Operation(summary = "교재 세트 담기",
            description = """
                    과정에 연관된 교재 세트를 장바구니에 담습니다.
                    판매 중이 아닌 교재(품절·판매 중지)와 이미 장바구니에 담긴 교재는 담기지 않습니다.
                    같은 회원이 동시에 담아 충돌하면 409이며, 다시 시도하면 됩니다.
                    """)
    @LoginRequiredErrors
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "교재 세트 담기 성공"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "잘못된 과정 ID 타입",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(name = "잘못된 과정 ID 타입", value = SwaggerExamples.INVALID_INPUT)
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "과정 또는 회원 없음",
                    content = @Content(
                            mediaType = "application/json",
                            examples = {
                                @ExampleObject(name = "없는 과정", value = COURSE_NOT_FOUND),
                                @ExampleObject(name = "없는 회원", value = MEMBER_NOT_FOUND)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "409",
                    description = "동시 담기 충돌",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(name = "동시 담기 충돌", value = SwaggerExamples.CONCURRENT_UPDATE)))
    })
    ApiResponse<CourseBookCartResponse> addCartCourseSet(Long memberId, Long courseId);
}