
package com.stacktion.textbook.course.controller;

import java.util.List;

import com.stacktion.textbook.course.dto.CourseBookResponse;
import com.stacktion.textbook.course.dto.CourseResponse;
import com.stacktion.textbook.global.response.ApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

public interface CourseApi {

    @Operation(
            summary = "과정 목록 조회",
            description = """
                    활성화된 과정 목록을 조회합니다.
                    과정 ID 오름차순으로 정렬하여 반환합니다.
                    """
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "과정 목록 조회 성공"
            )
    })
    ApiResponse<List<CourseResponse>> getCourses();

    @Operation(
            summary = "과정별 교재 목록 조회",
            description = """
                    활성 과정에 연결된 교재를 조회합니다.
                    판매 중지(INACTIVE) 교재는 제외하며 필수 교재를 우선 표시합니다.
                    필수 여부가 동일한 교재는 교재 ID 오름차순으로 정렬합니다.
                    존재하지 않거나 비활성화된 과정은 조회할 수 없습니다.
                    """
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "과정별 교재 목록 조회 성공"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "잘못된 과정 ID 타입",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(value = """
                                    {
                                      "success": false,
                                      "data": {
                                        "code": "INVALID_INPUT"
                                      },
                                      "message": "입력값이 올바르지 않습니다."
                                    }
                                    """)
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "존재하지 않거나 비활성화된 과정",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(value = """
                                    {
                                      "success": false,
                                      "data": {
                                        "code": "COURSE_NOT_FOUND"
                                      },
                                      "message": "과정을 찾을 수 없습니다."
                                    }
                                    """)
                    )
            )
    })
    ApiResponse<List<CourseBookResponse>> getCourseBooks(
            @Parameter(
                    description = "교재 목록을 조회할 과정의 ID",
                    required = true,
                    example = "1"
            )
            Long courseId
    );
}
