
package com.stacktion.textbook.review.controller;

import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.global.response.ApiResponse;
import com.stacktion.textbook.review.dto.MyReviewResponse;
import com.stacktion.textbook.review.dto.PublicReviewResponse;
import com.stacktion.textbook.review.dto.ReviewCreateRequest;
import com.stacktion.textbook.review.dto.ReviewPageResponse;
import com.stacktion.textbook.review.dto.ReviewRatingResponse;
import com.stacktion.textbook.review.dto.ReviewResponse;
import com.stacktion.textbook.review.dto.ReviewUpdateRequest;
import com.stacktion.textbook.review.service.ReviewService;

import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Review", description = "교재 리뷰 및 별점 API")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ReviewController implements ReviewApi {

    private final ReviewService reviewService;

    // 리뷰 작성
    @Override
    @PostMapping("/books/{bookId}/reviews")
    public ResponseEntity<ApiResponse<ReviewResponse>> createReview(
            @PathVariable("bookId") Long bookId,
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody ReviewCreateRequest request
    ) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(
                        reviewService.createReview(
                                bookId,
                                memberId,
                                request
                        ),
                        "리뷰가 작성되었습니다."
                ));
    }

    // 교재별 공개 리뷰 목록 조회
    @Override
    @GetMapping("/books/{bookId}/reviews")
    public ApiResponse<ReviewPageResponse<PublicReviewResponse>> getPublicReviews(
            @PathVariable("bookId") Long bookId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size
    ) {

        return ApiResponse.ok(
                ReviewPageResponse.from(
                        reviewService.getPublicReviews(
                                bookId,
                                createPageable(page, size)
                        )
                )
        );
    }

    // 공개 리뷰 상세 조회
    @Override
    @GetMapping("/reviews/{reviewId}")
    public ApiResponse<PublicReviewResponse> getPublicReview(
            @PathVariable("reviewId") Long reviewId
    ) {

        return ApiResponse.ok(
                reviewService.getPublicReview(reviewId)
        );
    }

    // 교재 평균 별점 및 리뷰 수 조회
    @Override
    @GetMapping("/books/{bookId}/ratings")
    public ApiResponse<ReviewRatingResponse> getRatingSummary(
            @PathVariable("bookId") Long bookId
    ) {

        return ApiResponse.ok(
                reviewService.getRatingSummary(bookId)
        );
    }

    // 로그인 회원의 리뷰 목록 조회
    @Override
    @GetMapping("/members/me/reviews")
    public ApiResponse<ReviewPageResponse<MyReviewResponse>> getMyReviews(
            @AuthenticationPrincipal Long memberId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size
    ) {

        return ApiResponse.ok(
                ReviewPageResponse.from(
                        reviewService.getMyReviews(
                                memberId,
                                createPageable(page, size)
                        )
                )
        );
    }

    // 리뷰 수정: 작성자만 허용
    @Override
    @PatchMapping("/reviews/{reviewId}")
    public ApiResponse<ReviewResponse> updateReview(
            @PathVariable("reviewId") Long reviewId,
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody ReviewUpdateRequest request
    ) {

        return ApiResponse.ok(
                reviewService.updateReview(
                        reviewId,
                        memberId,
                        request
                ),
                "리뷰가 수정되었습니다."
        );
    }

    // 리뷰 삭제: 작성자 또는 관리자 허용
    @Override
    @DeleteMapping("/reviews/{reviewId}")
    public ResponseEntity<Void> deleteReview(
            @PathVariable("reviewId") Long reviewId,
            @AuthenticationPrincipal Long memberId,
            Authentication authentication
    ) {

        // JWT 인증 정보에서 관리자 권한 확인
        boolean isAdmin = authentication != null
                && authentication.getAuthorities()
                        .stream()
                        .anyMatch(authority ->
                                "ROLE_ADMIN".equals(
                                        authority.getAuthority()
                                ));

        reviewService.deleteReview(
                reviewId,
                memberId,
                isAdmin
        );

        return ResponseEntity.noContent().build();
    }

    // 페이징 검증 및 최신순 정렬
    private Pageable createPageable(int page, int size) {

        if (page < 0 || size < 1 || size > 100) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        // JPA 조회 오프셋의 정수 범위 초과 방지
        if ((long) page * size > Integer.MAX_VALUE) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        return PageRequest.of(
                page,
                size,
                Sort.by(
                        Sort.Order.desc("createdAt"),
                        Sort.Order.desc("id")
                )
        );
    }
}
