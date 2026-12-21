
package com.stacktion.textbook.review.controller;

import com.stacktion.textbook.global.config.LoginRequiredErrors;
import com.stacktion.textbook.global.config.SwaggerExamples;
import com.stacktion.textbook.global.response.ApiResponse;
import com.stacktion.textbook.review.dto.MyReviewResponse;
import com.stacktion.textbook.review.dto.PublicReviewResponse;
import com.stacktion.textbook.review.dto.ReviewCreateRequest;
import com.stacktion.textbook.review.dto.ReviewPageResponse;
import com.stacktion.textbook.review.dto.ReviewRatingResponse;
import com.stacktion.textbook.review.dto.ReviewResponse;
import com.stacktion.textbook.review.dto.ReviewUpdateRequest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

public interface ReviewApi {

    // 1. 리뷰 작성
    @Operation(
            summary = "리뷰 작성",
            description = """
                    로그인 및 결제 완료(PAID) 상태의 주문 상품이 필요합니다.
                    본인이 구매한 주문 상품 하나당 리뷰 하나를 작성할 수 있습니다.
                    판매 중지(INACTIVE) 교재에는 신규 리뷰를 작성할 수 없습니다.

                    orderItemId: 필수, 양수
                    rating: 필수, 정수 1~5
                    content: 필수, 공백 불가, 최대 4000자

                    경로의 교재 ID와 주문 상품의 교재 ID가 다르면 400을 반환합니다.
                    존재하지 않는 주문 상품 또는 구매 조건을 충족하지 못한 주문 상품은
                    403 PURCHASE_REQUIRED로 처리합니다.
                    """
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "201",
                    description = "리뷰 작성 성공"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "입력값 오류, 타입 불일치 또는 교재 ID 불일치",
                    content = @Content(
                            mediaType = "application/json",
                            examples = {
                                    @ExampleObject(
                                            name = "잘못된 입력값 또는 교재 ID 불일치",
                                            value = """
                                                    {
                                                      "success": false,
                                                      "data": {
                                                        "code": "INVALID_INPUT"
                                                      },
                                                      "message": "입력값이 올바르지 않습니다."
                                                    }
                                                    """
                                    ),
                                    @ExampleObject(
                                            name = "주문 상품 ID 누락",
                                            value = """
                                                    {
                                                      "success": false,
                                                      "data": {
                                                        "code": "INVALID_INPUT"
                                                      },
                                                      "message": "orderItemId: 주문 상품 ID는 필수입니다."
                                                    }
                                                    """
                                    ),
                                    @ExampleObject(
                                            name = "별점 범위 초과",
                                            value = """
                                                    {
                                                      "success": false,
                                                      "data": {
                                                        "code": "INVALID_INPUT"
                                                      },
                                                      "message": "rating: 별점은 5점 이하여야 합니다."
                                                    }
                                                    """
                                    ),
                                    @ExampleObject(
                                            name = "리뷰 내용 누락 또는 공백",
                                            value = """
                                                    {
                                                      "success": false,
                                                      "data": {
                                                        "code": "INVALID_INPUT"
                                                      },
                                                      "message": "content: 리뷰 내용은 필수입니다."
                                                    }
                                                    """
                                    )
                            }
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "403",
                    description = "타인의 주문 상품 또는 구매 조건 미충족",
                    content = @Content(
                            mediaType = "application/json",
                            examples = {
                                    @ExampleObject(
                                            name = "타인의 주문 상품",
                                            value = SwaggerExamples.FORBIDDEN
                                    ),
                                    @ExampleObject(
                                            name = "존재하지 않는 주문 상품 또는 구매 조건 미충족",
                                            value = """
                                                    {
                                                      "success": false,
                                                      "data": {
                                                        "code": "PURCHASE_REQUIRED"
                                                      },
                                                      "message": "구입한 교재만 리뷰를 작성할 수 있습니다."
                                                    }
                                                    """
                                    )
                            }
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "판매 중지 교재",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(value = """
                                    {
                                      "success": false,
                                      "data": {
                                        "code": "BOOK_NOT_FOUND"
                                      },
                                      "message": "교재를 찾을 수 없습니다."
                                    }
                                    """)
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "409",
                    description = "이미 리뷰를 작성한 주문 상품 또는 동시 중복 등록",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(value = """
                                    {
                                      "success": false,
                                      "data": {
                                        "code": "DUPLICATE_REVIEW"
                                      },
                                      "message": "이미 리뷰를 작성한 주문 상품입니다."
                                    }
                                    """)
                    )
            )
    })
    @LoginRequiredErrors
    ResponseEntity<ApiResponse<ReviewResponse>> createReview(
            @Parameter(
                    description = "리뷰를 작성할 교재의 ID",
                    required = true,
                    example = "21"
            )
            Long bookId,

            @Parameter(hidden = true)
            Long memberId,

            ReviewCreateRequest request
    );

    // 2. 교재별 공개 리뷰 목록 조회
    @Operation(
            summary = "교재별 리뷰 목록 조회",
            description = """
                    로그인 없이 조회할 수 있습니다.
                    결제 완료(PAID) 주문의 공개 리뷰를 최신순으로 조회합니다.
                    취소된 주문의 리뷰는 공개 목록에서 제외됩니다.
                    판매 중지(INACTIVE) 교재는 조회할 수 없습니다.
                    작성자 이름은 마스킹하여 반환합니다.

                    page: 0 이상
                    size: 1~100
                    page와 size의 곱은 Integer.MAX_VALUE 이하여야 합니다.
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
                    description = "잘못된 파라미터 타입, 페이징 범위 또는 오프셋 범위 초과",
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
                    description = "존재하지 않거나 판매 중지된 교재",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(value = """
                                    {
                                      "success": false,
                                      "data": {
                                        "code": "BOOK_NOT_FOUND"
                                      },
                                      "message": "교재를 찾을 수 없습니다."
                                    }
                                    """)
                    )
            )
    })
    ApiResponse<ReviewPageResponse<PublicReviewResponse>> getPublicReviews(
            @Parameter(
                    description = "리뷰 목록을 조회할 교재의 ID",
                    required = true,
                    example = "21"
            )
            Long bookId,

            @Parameter(
                    description = "페이지 번호 (0부터 시작)",
                    schema = @Schema(
                            type = "integer",
                            minimum = "0",
                            defaultValue = "0"
                    )
            )
            int page,

            @Parameter(
                    description = "페이지당 리뷰 수 (1~100)",
                    schema = @Schema(
                            type = "integer",
                            minimum = "1",
                            maximum = "100",
                            defaultValue = "20"
                    )
            )
            int size
    );

    // 3. 공개 리뷰 상세 조회
    @Operation(
            summary = "리뷰 상세 조회",
            description = """
                    로그인 없이 공개 리뷰를 조회할 수 있습니다.
                    결제 완료(PAID) 주문의 리뷰만 공개 조회할 수 있습니다.
                    주문이 취소되거나 교재가 판매 중지(INACTIVE)된 경우
                    해당 리뷰는 공개 조회 대상에서 제외됩니다.
                    작성자 이름은 마스킹하여 반환합니다.
                    """
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "리뷰 상세 조회 성공"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "잘못된 리뷰 ID 타입",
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
                    description = "존재하지 않거나 공개 대상이 아닌 리뷰",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(value = """
                                    {
                                      "success": false,
                                      "data": {
                                        "code": "REVIEW_NOT_FOUND"
                                      },
                                      "message": "리뷰를 찾을 수 없습니다."
                                    }
                                    """)
                    )
            )
    })
    ApiResponse<PublicReviewResponse> getPublicReview(
            @Parameter(
                    description = "조회할 리뷰의 ID",
                    required = true,
                    example = "1"
            )
            Long reviewId
    );

    // 4. 교재 평균 별점 및 리뷰 수 조회
    @Operation(
            summary = "교재 별점 집계 조회",
            description = """
                    공개 리뷰의 평균 별점과 리뷰 수를 반환합니다.
                    결제 완료(PAID) 주문의 리뷰만 집계합니다.
                    취소된 주문의 리뷰는 집계 대상에서 제외됩니다.
                    판매 중지(INACTIVE) 교재는 조회할 수 없습니다.
                    평균 별점은 소수점 첫째 자리까지 반올림합니다.
                    공개 리뷰가 없으면 평균 별점은 null, 리뷰 수는 0입니다.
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
                    responseCode = "400",
                    description = "잘못된 교재 ID 타입",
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
                    description = "존재하지 않거나 판매 중지된 교재",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(value = """
                                    {
                                      "success": false,
                                      "data": {
                                        "code": "BOOK_NOT_FOUND"
                                      },
                                      "message": "교재를 찾을 수 없습니다."
                                    }
                                    """)
                    )
            )
    })
    ApiResponse<ReviewRatingResponse> getRatingSummary(
            @Parameter(
                    description = "별점을 집계할 교재의 ID",
                    required = true,
                    example = "21"
            )
            Long bookId
    );

    // 5. 로그인 회원의 리뷰 목록 조회
    @Operation(
            summary = "내 리뷰 목록 조회",
            description = """
                    로그인 회원이 작성한 리뷰를 최신순으로 조회합니다.
                    주문 취소 또는 교재 판매 중지 이후에도
                    본인이 작성한 기존 리뷰를 조회할 수 있습니다.

                    page: 0 이상
                    size: 1~100
                    page와 size의 곱은 Integer.MAX_VALUE 이하여야 합니다.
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
                    description = "잘못된 파라미터 타입, 페이징 범위 또는 오프셋 범위 초과",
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
            )
    })
    @LoginRequiredErrors
    ApiResponse<ReviewPageResponse<MyReviewResponse>> getMyReviews(
            @Parameter(hidden = true)
            Long memberId,

            @Parameter(
                    description = "페이지 번호 (0부터 시작)",
                    schema = @Schema(
                            type = "integer",
                            minimum = "0",
                            defaultValue = "0"
                    )
            )
            int page,

            @Parameter(
                    description = "페이지당 리뷰 수 (1~100)",
                    schema = @Schema(
                            type = "integer",
                            minimum = "1",
                            maximum = "100",
                            defaultValue = "20"
                    )
            )
            int size
    );

    // 6. 리뷰 수정
    @Operation(
            summary = "리뷰 수정",
            description = """
                    리뷰 작성자만 수정할 수 있습니다.
                    관리자라도 본인이 작성하지 않은 리뷰는 수정할 수 없습니다.
                    별점과 리뷰 내용을 모두 입력해야 합니다.

                    rating: 필수, 정수 1~5
                    content: 필수, 공백 불가, 최대 4000자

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
                    description = "입력값 오류 또는 타입 불일치",
                    content = @Content(
                            mediaType = "application/json",
                            examples = {
                                    @ExampleObject(
                                            name = "잘못된 입력값",
                                            value = """
                                                    {
                                                      "success": false,
                                                      "data": {
                                                        "code": "INVALID_INPUT"
                                                      },
                                                      "message": "입력값이 올바르지 않습니다."
                                                    }
                                                    """
                                    ),
                                    @ExampleObject(
                                            name = "별점 누락",
                                            value = """
                                                    {
                                                      "success": false,
                                                      "data": {
                                                        "code": "INVALID_INPUT"
                                                      },
                                                      "message": "rating: 별점은 필수입니다."
                                                    }
                                                    """
                                    ),
                                    @ExampleObject(
                                            name = "별점 범위 미달",
                                            value = """
                                                    {
                                                      "success": false,
                                                      "data": {
                                                        "code": "INVALID_INPUT"
                                                      },
                                                      "message": "rating: 별점은 1점 이상이어야 합니다."
                                                    }
                                                    """
                                    ),
                                    @ExampleObject(
                                            name = "리뷰 내용 길이 초과",
                                            value = """
                                                    {
                                                      "success": false,
                                                      "data": {
                                                        "code": "INVALID_INPUT"
                                                      },
                                                      "message": "content: 리뷰 내용은 4000자 이하여야 합니다."
                                                    }
                                                    """
                                    )
                            }
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "403",
                    description = "리뷰 작성자가 아님",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = SwaggerExamples.FORBIDDEN
                            )
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "존재하지 않는 리뷰",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(value = """
                                    {
                                      "success": false,
                                      "data": {
                                        "code": "REVIEW_NOT_FOUND"
                                      },
                                      "message": "리뷰를 찾을 수 없습니다."
                                    }
                                    """)
                    )
            )
    })
    @LoginRequiredErrors
    ApiResponse<ReviewResponse> updateReview(
            @Parameter(
                    description = "수정할 리뷰의 ID",
                    required = true,
                    example = "1"
            )
            Long reviewId,

            @Parameter(hidden = true)
            Long memberId,

            ReviewUpdateRequest request
    );

    // 7. 리뷰 삭제
    @Operation(
            summary = "리뷰 삭제",
            description = """
                    리뷰 작성자 또는 관리자만 삭제할 수 있습니다.
                    주문 취소 또는 교재 판매 중지 이후에도
                    권한이 있는 사용자는 기존 리뷰를 삭제할 수 있습니다.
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
                    responseCode = "400",
                    description = "잘못된 리뷰 ID 타입",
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
                    responseCode = "403",
                    description = "리뷰 작성자 또는 관리자가 아님",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = SwaggerExamples.FORBIDDEN
                            )
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "존재하지 않거나 이미 삭제된 리뷰",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(value = """
                                    {
                                      "success": false,
                                      "data": {
                                        "code": "REVIEW_NOT_FOUND"
                                      },
                                      "message": "리뷰를 찾을 수 없습니다."
                                    }
                                    """)
                    )
            )
    })
    @LoginRequiredErrors
    ResponseEntity<Void> deleteReview(
            @Parameter(
                    description = "삭제할 리뷰의 ID",
                    required = true,
                    example = "1"
            )
            Long reviewId,

            @Parameter(hidden = true)
            Long memberId,

            @Parameter(hidden = true)
            Authentication authentication
    );
}
