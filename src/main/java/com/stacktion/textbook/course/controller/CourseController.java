package com.stacktion.textbook.course.controller;

import java.util.List;

import com.stacktion.textbook.course.dto.CourseBookResponse;
import com.stacktion.textbook.course.dto.CourseResponse;
import com.stacktion.textbook.course.service.CourseService;
import com.stacktion.textbook.global.response.ApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Course", description = "과정 및 과정별 교재 API")
@RestController
@RequestMapping("/api/courses")
@RequiredArgsConstructor
public class CourseController {

    private final CourseService courseService;

    @Operation(
            summary = "과정 목록 조회",
            description = "활성화된 과정 목록을 조회합니다."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "과정 목록 조회 성공"
            )
    })
    @GetMapping
    public ApiResponse<List<CourseResponse>> getCourses() {

        return ApiResponse.ok(courseService.getCourses());
    }

    @Operation(
            summary = "과정별 교재 목록 조회",
            description = "활성 과정에 연결된 교재를 조회합니다. "
                    + "판매 중지 교재는 제외하며 필수 교재를 우선 표시합니다."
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
    @GetMapping("/{courseId}/books")
    public ApiResponse<List<CourseBookResponse>> getCourseBooks(
            @PathVariable("courseId") Long courseId
    ) {

        return ApiResponse.ok(
                courseService.getCourseBooks(courseId)
        );
    }
}