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

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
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
public class ReviewController {

    private final ReviewService reviewService;

    // 리뷰 작성
    @Operation(
            summary = "리뷰 작성",
            description = """
                    로그인 및 결제 완료된 주문 상품이 필요합니다.
                    주문 상품 하나당 리뷰 하나를 작성할 수 있습니다.
                    경로의 교재 ID와 주문 상품의 교재 ID가 다르면 400을 반환합니다.
                    """
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "201",
                    description = "리뷰 작성 성공"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "입력값 오류 또는 교재 ID 불일치",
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
                    responseCode = "401",
                    description = "로그인 필요",
                    content = @Content
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "403",
                    description = "FORBIDDEN: 타인의 주문 상품 / PURCHASE_REQUIRED: 구매 조건 미충족",
                    content = @Content
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "판매 중지 교재",
                    content = @Content
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "409",
                    description = "DUPLICATE_REVIEW: 이미 작성된 리뷰",
                    content = @Content
            )
    })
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
    @Operation(
            summary = "교재별 리뷰 목록 조회",
            description = """
                    로그인 없이 조회할 수 있습니다.
                    결제 완료 주문의 공개 리뷰를 최신순으로 조회합니다.
                    작성자 이름은 마스킹하여 반환합니다.

                    page: 0 이상
                    size: 1~100
                    정렬: createdAt DESC, id DESC
                    """
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "리뷰 목록 조회 성공"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "잘못된 페이징 입력값 또는 오프셋 범위 초과",
                    content = @Content
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "존재하지 않거나 판매 중지된 교재",
                    content = @Content
            )
    })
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
    @Operation(
            summary = "리뷰 상세 조회",
            description = """
                    로그인 없이 공개 리뷰를 조회할 수 있습니다.
                    작성자 이름은 마스킹하여 반환합니다.
                    """
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "리뷰 상세 조회 성공"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "존재하지 않거나 공개 대상이 아닌 리뷰",
                    content = @Content
            )
    })
    @GetMapping("/reviews/{reviewId}")
    public ApiResponse<PublicReviewResponse> getPublicReview(
            @PathVariable("reviewId") Long reviewId
    ) {

        return ApiResponse.ok(
                reviewService.getPublicReview(reviewId)
        );
    }

    // 교재 평균 별점 및 리뷰 수 조회
    @Operation(
            summary = "교재 별점 집계 조회",
            description = """
                    공개 리뷰의 평균 별점과 리뷰 수를 반환합니다.
                    평균 별점은 소수점 첫째 자리까지 반올림합니다.
                    리뷰가 없으면 평균 별점은 null, 리뷰 수는 0입니다.
                    """
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "별점 집계 조회 성공",
                    content = @Content(
                            mediaType = "application/json",
                            examples = {
                                    @ExampleObject(
                                            name = "리뷰가 있는 교재",
                                            value = """
                                                    {
                                                      "success": true,
                                                      "data": {
                                                        "bookId": 21,
                                                        "averageRating": 4.5,
                                                        "reviewCount": 2
                                                      },
                                                      "message": null
                                                    }
                                                    """
                                    ),
                                    @ExampleObject(
                                            name = "리뷰가 없는 교재",
                                            value = """
                                                    {
                                                      "success": true,
                                                      "data": {
                                                        "bookId": 21,
                                                        "averageRating": null,
                                                        "reviewCount": 0
                                                      },
                                                      "message": null
                                                    }
                                                    """
                                    )
                            }
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "존재하지 않거나 판매 중지된 교재",
                    content = @Content
            )
    })
    @GetMapping("/books/{bookId}/ratings")
    public ApiResponse<ReviewRatingResponse> getRatingSummary(
            @PathVariable("bookId") Long bookId
    ) {

        return ApiResponse.ok(
                reviewService.getRatingSummary(bookId)
        );
    }

    // 로그인 회원의 리뷰 목록 조회
    @Operation(
            summary = "내 리뷰 목록 조회",
            description = """
                    로그인 회원이 작성한 리뷰를 최신순으로 조회합니다.
                    주문 취소 또는 교재 판매 중지 이후에도
                    본인이 작성한 기존 리뷰를 조회할 수 있습니다.

                    page: 0 이상
                    size: 1~100
                    정렬: createdAt DESC, id DESC
                    """
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "내 리뷰 목록 조회 성공"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "잘못된 페이징 입력값 또는 오프셋 범위 초과",
                    content = @Content
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "로그인 필요",
                    content = @Content
            )
    })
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
    @Operation(
            summary = "리뷰 수정",
            description = """
                    리뷰 작성자만 수정할 수 있습니다.
                    별점과 리뷰 내용을 모두 입력해야 합니다.
                    기존 리뷰는 주문 취소 또는 교재 판매 중지 이후에도
                    작성자가 수정할 수 있습니다.
                    """
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "리뷰 수정 성공"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "입력값 오류",
                    content = @Content
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "로그인 필요",
                    content = @Content
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "403",
                    description = "리뷰 작성자가 아님",
                    content = @Content
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "존재하지 않는 리뷰",
                    content = @Content
            )
    })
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
    @Operation(
            summary = "리뷰 삭제",
            description = """
                    리뷰 작성자 또는 관리자만 삭제할 수 있습니다.
                    삭제 성공 시 응답 본문 없이 204를 반환합니다.
                    이미 삭제된 리뷰를 다시 요청하면 404를 반환합니다.
                    """
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "204",
                    description = "리뷰 삭제 성공",
                    content = @Content
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "로그인 필요",
                    content = @Content
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "403",
                    description = "작성자 또는 관리자가 아님",
                    content = @Content
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "존재하지 않거나 이미 삭제된 리뷰",
                    content = @Content
            )
    })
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