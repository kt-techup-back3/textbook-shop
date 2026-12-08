package com.stacktion.textbook.cart.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.stacktion.textbook.cart.service.CourseBookCartService;
import com.stacktion.textbook.global.response.ApiResponse;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@Tag(name = "CourseBookCart", description = "교재 세트 장바구니 담기 API")
@RestController
@RequestMapping("/api/cart-items")
@RequiredArgsConstructor
public class CourseBookCartController {
	
	private final CourseBookCartService bookCartService; 
	
	// 교재 세트를 장바구니에 담기
	@PostMapping("/courses/{courseId}")
	public ApiResponse<List<Long>> addCartCourseSet(
			@AuthenticationPrincipal Long memberId,
			@PathVariable("courseId") Long courseId) {
		
		return ApiResponse.ok(bookCartService.addCourseBooks(memberId, courseId), "교재 세트를 장바구니에 담았습니다.");
		
	}
}
