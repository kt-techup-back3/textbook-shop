
package com.stacktion.textbook.course.controller;

import java.util.List;

import com.stacktion.textbook.course.dto.CourseBookResponse;
import com.stacktion.textbook.course.dto.CourseResponse;
import com.stacktion.textbook.course.service.CourseService;
import com.stacktion.textbook.global.response.ApiResponse;

import io.swagger.v3.oas.annotations.tags.Tag;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Course", description = "과정 및 과정별 교재 API")
@RestController
@RequestMapping("/api/courses")
@RequiredArgsConstructor
public class CourseController implements CourseApi {

    private final CourseService courseService;

    @Override
    @GetMapping
    public ApiResponse<List<CourseResponse>> getCourses() {

        return ApiResponse.ok(courseService.getCourses());
    }

    @Override
    @GetMapping("/{courseId}/books")
    public ApiResponse<List<CourseBookResponse>> getCourseBooks(
            @PathVariable("courseId") Long courseId
    ) {

        return ApiResponse.ok(
                courseService.getCourseBooks(courseId)
        );
    }
}
