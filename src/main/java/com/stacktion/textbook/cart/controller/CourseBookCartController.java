package com.stacktion.textbook.cart.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.stacktion.textbook.cart.dto.CourseBookCartResponse;
import com.stacktion.textbook.cart.service.CourseBookCartService;
import com.stacktion.textbook.global.response.ApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@Tag(name = "Course Book Cart", description = "교재 세트 장바구니 담기 API")
@RestController
@RequestMapping("/api/cart-items")
@RequiredArgsConstructor
public class CourseBookCartController {

    private final CourseBookCartService courseBookCartService;

    // 교재 세트를 장바구니에 담기
    @Operation(summary = "교재 세트 담기",
            description = """
                    과정에 연관된 교재 세트를 장바구니에 담습니다.
                    판매 중이 아닌 교재(품절·판매 중지)와 이미 장바구니에 담긴 교재는 담기지 않습니다.
                    """)
    @PostMapping("/courses/{courseId}")
    public ApiResponse<CourseBookCartResponse> addCartCourseSet(@AuthenticationPrincipal Long memberId,
            @PathVariable("courseId") Long courseId) {
        CourseBookCartResponse response = courseBookCartService.addCourseBooks(memberId, courseId);

        return ApiResponse.ok(response, response.createMessage());

    }
}