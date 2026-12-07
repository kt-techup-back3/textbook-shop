package com.stacktion.textbook.course.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.stacktion.textbook.course.entity.Course;

public record CourseResponse(
        Long courseId,
        String name,
        String category,
        String description,
        @JsonProperty("isActive") boolean isActive
) {

    // Course Entity를 과정 조회용 DTO로 변환
    public static CourseResponse from(Course course) {
        return new CourseResponse(
                course.getId(),
                course.getName(),
                course.getCategory(),
                course.getDescription(),
                course.isActive()
        );
    }
}