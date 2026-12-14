package com.stacktion.textbook.review.controller;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.stacktion.textbook.global.config.SecurityConfig;
import com.stacktion.textbook.global.security.JwtTokenProvider;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.global.exception.GlobalExceptionHandler;
import com.stacktion.textbook.review.dto.*;
import com.stacktion.textbook.review.service.ReviewService;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.data.domain.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(ReviewController.class)
@Import({SecurityConfig.class, JwtTokenProvider.class, GlobalExceptionHandler.class})
class ReviewControllerTest {
    @Autowired private MockMvc mvc;
    @Autowired private JwtTokenProvider tokens;
    @MockitoBean private ReviewService reviewService;
    private static final long BOOK = 11L, MEMBER = 22L, ITEM = 33L, REVIEW = 44L;
    private static final LocalDateTime TIME = LocalDateTime.of(2026, 12, 12, 12, 30, 15);
    private static final String LIST = "/api/books/11/reviews";
    private static final String DETAIL = "/api/reviews/44";
    private static final String MY = "/api/members/me/reviews";
    private static final String RATING = "/api/books/11/ratings";
    private static final String CREATE = "{\"orderItemId\":33,\"rating\":5,\"content\":\"테스트 리뷰\"}";
    private static final String UPDATE = "{\"rating\":4,\"content\":\"수정 리뷰\"}";
    private static final Pageable PAGE = PageRequest.of(0, 20, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request, String role) {
        return request.header("Authorization", "Bearer " + tokens.createToken(MEMBER, "review@test.com", role));
    }
    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType("application/json").content(body);
    }
    private ReviewResponse response(int rating, String content) {
        return new ReviewResponse(REVIEW, BOOK, rating, content, TIME, TIME);
    }
    private PublicReviewResponse publicResponse() {
        return new PublicReviewResponse(REVIEW, BOOK, "테*****", 5, "테스트 리뷰", TIME, TIME);
    }
    private void error(MockHttpServletRequestBuilder request, int statusCode, String code) throws Exception {
        mvc.perform(request).andExpect(status().is(statusCode))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data.code").value(code));
    }

    // 01. 리뷰 작성 201 및 JWT 회원 ID 전달
    @Test
    @DisplayName("리뷰 작성 201 및 JWT 회원 ID 전달")
    void createsReview() throws Exception {
        when(reviewService.createReview(eq(BOOK), eq(MEMBER), any())).thenReturn(response(5, "테스트 리뷰"));
        mvc.perform(auth(json(post(LIST), CREATE), "USER")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true)).andExpect(jsonPath("$.data.reviewId").value(REVIEW))
                .andExpect(jsonPath("$.data.bookId").value(BOOK)).andExpect(jsonPath("$.data.rating").value(5));
        verify(reviewService).createReview(BOOK, MEMBER, new ReviewCreateRequest(ITEM, 5, "테스트 리뷰"));
    }

    // 02. 비로그인 Create 요청 401
    @Test
    @DisplayName("비로그인 Create 요청 401")
    void anonymousCreate() throws Exception {
        error(json(post(LIST), CREATE), 401, "UNAUTHORIZED");
        verifyNoInteractions(reviewService);
    }

    // 03. 비로그인 Update 요청 401
    @Test
    @DisplayName("비로그인 Update 요청 401")
    void anonymousUpdate() throws Exception {
        error(json(patch(DETAIL), UPDATE), 401, "UNAUTHORIZED");
        verifyNoInteractions(reviewService);
    }

    // 04. 비로그인 Delete 요청 401
    @Test
    @DisplayName("비로그인 Delete 요청 401")
    void anonymousDelete() throws Exception {
        error(delete(DETAIL), 401, "UNAUTHORIZED");
        verifyNoInteractions(reviewService);
    }

    // 05. 비로그인 My 요청 401
    @Test
    @DisplayName("비로그인 My 요청 401")
    void anonymousMy() throws Exception {
        error(get(MY), 401, "UNAUTHORIZED");
        verifyNoInteractions(reviewService);
    }

    // 06. 비로그인 공개 목록 및 페이징 JSON 구조
    @Test
    @DisplayName("비로그인 공개 목록 및 페이징 JSON 구조")
    void publicList() throws Exception {
        when(reviewService.getPublicReviews(BOOK, PAGE)).thenReturn(new PageImpl<>(List.of(publicResponse()), PAGE, 1));
        mvc.perform(get(LIST)).andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].authorName").value("테*****"))
                .andExpect(jsonPath("$.data.content[0].createdAt").value("2026-12-12T12:30:15"))
                .andExpect(jsonPath("$.data.page").value(0)).andExpect(jsonPath("$.data.size").value(20))
                .andExpect(jsonPath("$.data.totalElements").value(1)).andExpect(jsonPath("$.data.totalPages").value(1))
                .andExpect(jsonPath("$.data.first").value(true)).andExpect(jsonPath("$.data.last").value(true))
                .andExpect(jsonPath("$.data.pageable").doesNotExist()).andExpect(jsonPath("$.data.sort").doesNotExist());
        verify(reviewService).getPublicReviews(BOOK, PAGE);
    }

    // 07. 비로그인 공개 상세 200
    @Test
    @DisplayName("비로그인 공개 상세 200")
    void publicDetail() throws Exception {
        when(reviewService.getPublicReview(REVIEW)).thenReturn(publicResponse());
        mvc.perform(get(DETAIL)).andExpect(status().isOk()).andExpect(jsonPath("$.data.reviewId").value(REVIEW));
    }

    // 08. 비로그인 별점 조회 200
    @Test
    @DisplayName("비로그인 별점 조회 200")
    void ratings() throws Exception {
        when(reviewService.getRatingSummary(BOOK)).thenReturn(new ReviewRatingResponse(BOOK, 4.5, 2));
        mvc.perform(get(RATING)).andExpect(status().isOk()).andExpect(jsonPath("$.data.averageRating").value(4.5)).andExpect(jsonPath("$.data.reviewCount").value(2));
    }

    // 09. 리뷰 없는 교재 평균 null
    @Test
    @DisplayName("리뷰 없는 교재 평균 null")
    void emptyRatings() throws Exception {
        when(reviewService.getRatingSummary(BOOK)).thenReturn(new ReviewRatingResponse(BOOK, null, 0));
        mvc.perform(get(RATING)).andExpect(status().isOk()).andExpect(jsonPath("$.data.averageRating").value(org.hamcrest.Matchers.nullValue())).andExpect(jsonPath("$.data.reviewCount").value(0));
    }

    // 10. 본인 리뷰 JWT 회원 ID 및 DTO 전달
    @Test
    @DisplayName("본인 리뷰 JWT 회원 ID 및 DTO 전달")
    void myReviews() throws Exception {
        when(reviewService.getMyReviews(MEMBER, PAGE)).thenReturn(new PageImpl<>(List.of(new MyReviewResponse(REVIEW, BOOK, "Java 입문", 5, "테스트 리뷰", TIME, TIME)), PAGE, 1));
        mvc.perform(auth(get(MY), "USER")).andExpect(status().isOk()).andExpect(jsonPath("$.data.content[0].bookTitle").value("Java 입문"));
        verify(reviewService).getMyReviews(MEMBER, PAGE);
    }

    // 11. 리뷰 수정 200
    @Test
    @DisplayName("리뷰 수정 200")
    void updates() throws Exception {
        when(reviewService.updateReview(eq(REVIEW), eq(MEMBER), any())).thenReturn(response(4, "수정 리뷰"));
        mvc.perform(auth(json(patch(DETAIL), UPDATE), "USER")).andExpect(status().isOk()).andExpect(jsonPath("$.data.rating").value(4));
        verify(reviewService).updateReview(REVIEW, MEMBER, new ReviewUpdateRequest(4, "수정 리뷰"));
    }

    // 12. USER 삭제 204 및 관리자 여부 전달
    @Test
    @DisplayName("USER 삭제 204 및 관리자 여부 전달")
    void deletesUSER() throws Exception {
        mvc.perform(auth(delete(DETAIL), "USER")).andExpect(status().isNoContent()).andExpect(content().string(""));
        verify(reviewService).deleteReview(REVIEW, MEMBER, false);
    }

    // 13. ADMIN 삭제 204 및 관리자 여부 전달
    @Test
    @DisplayName("ADMIN 삭제 204 및 관리자 여부 전달")
    void deletesADMIN() throws Exception {
        mvc.perform(auth(delete(DETAIL), "ADMIN")).andExpect(status().isNoContent()).andExpect(content().string(""));
        verify(reviewService).deleteReview(REVIEW, MEMBER, true);
    }

    // 14. 작성 입력 오류 missingItem 400
    @Test
    @DisplayName("작성 입력 오류 missingItem 400")
    void missingItem() throws Exception {
        error(auth(json(post(LIST), "{\"rating\":5,\"content\":\"ok\"}"), "USER"), 400, "INVALID_INPUT");
        verifyNoInteractions(reviewService);
    }

    // 15. 작성 입력 오류 zeroItem 400
    @Test
    @DisplayName("작성 입력 오류 zeroItem 400")
    void zeroItem() throws Exception {
        error(auth(json(post(LIST), "{\"orderItemId\":0,\"rating\":5,\"content\":\"ok\"}"), "USER"), 400, "INVALID_INPUT");
        verifyNoInteractions(reviewService);
    }

    // 16. 작성 입력 오류 missingRating 400
    @Test
    @DisplayName("작성 입력 오류 missingRating 400")
    void missingRating() throws Exception {
        error(auth(json(post(LIST), "{\"orderItemId\":33,\"content\":\"ok\"}"), "USER"), 400, "INVALID_INPUT");
        verifyNoInteractions(reviewService);
    }

    // 17. 작성 입력 오류 lowRating 400
    @Test
    @DisplayName("작성 입력 오류 lowRating 400")
    void lowRating() throws Exception {
        error(auth(json(post(LIST), "{\"orderItemId\":33,\"rating\":0,\"content\":\"ok\"}"), "USER"), 400, "INVALID_INPUT");
        verifyNoInteractions(reviewService);
    }

    // 18. 작성 입력 오류 highRating 400
    @Test
    @DisplayName("작성 입력 오류 highRating 400")
    void highRating() throws Exception {
        error(auth(json(post(LIST), "{\"orderItemId\":33,\"rating\":6,\"content\":\"ok\"}"), "USER"), 400, "INVALID_INPUT");
        verifyNoInteractions(reviewService);
    }

    // 19. 작성 입력 오류 blankContent 400
    @Test
    @DisplayName("작성 입력 오류 blankContent 400")
    void blankContent() throws Exception {
        error(auth(json(post(LIST), "{\"orderItemId\":33,\"rating\":5,\"content\":\"  \"}"), "USER"), 400, "INVALID_INPUT");
        verifyNoInteractions(reviewService);
    }

    // 20. 작성 입력 오류 missingContent 400
    @Test
    @DisplayName("작성 입력 오류 missingContent 400")
    void missingContent() throws Exception {
        error(auth(json(post(LIST), "{\"orderItemId\":33,\"rating\":5}"), "USER"), 400, "INVALID_INPUT");
        verifyNoInteractions(reviewService);
    }

    // 21. 작성 입력 오류 malformed 400
    @Test
    @DisplayName("작성 입력 오류 malformed 400")
    void malformed() throws Exception {
        error(auth(json(post(LIST), "{"), "USER"), 400, "INVALID_INPUT");
        verifyNoInteractions(reviewService);
    }

    // 22. 수정 입력 오류 missingUpdateRating 400
    @Test
    @DisplayName("수정 입력 오류 missingUpdateRating 400")
    void missingUpdateRating() throws Exception {
        error(auth(json(patch(DETAIL), "{\"content\":\"ok\"}"), "USER"), 400, "INVALID_INPUT");
        verifyNoInteractions(reviewService);
    }

    // 23. 수정 입력 오류 invalidUpdateRating 400
    @Test
    @DisplayName("수정 입력 오류 invalidUpdateRating 400")
    void invalidUpdateRating() throws Exception {
        error(auth(json(patch(DETAIL), "{\"rating\":6,\"content\":\"ok\"}"), "USER"), 400, "INVALID_INPUT");
        verifyNoInteractions(reviewService);
    }

    // 24. 수정 입력 오류 blankUpdate 400
    @Test
    @DisplayName("수정 입력 오류 blankUpdate 400")
    void blankUpdate() throws Exception {
        error(auth(json(patch(DETAIL), "{\"rating\":4,\"content\":\" \"}"), "USER"), 400, "INVALID_INPUT");
        verifyNoInteractions(reviewService);
    }

    // 25. 페이징 오류 negativePage 400
    @Test
    @DisplayName("페이징 오류 negativePage 400")
    void negativePage() throws Exception {
        error(get(LIST + "?page=-1"), 400, "INVALID_INPUT");
        verifyNoInteractions(reviewService);
    }

    // 26. 페이징 오류 zeroSize 400
    @Test
    @DisplayName("페이징 오류 zeroSize 400")
    void zeroSize() throws Exception {
        error(get(LIST + "?size=0"), 400, "INVALID_INPUT");
        verifyNoInteractions(reviewService);
    }

    // 27. 페이징 오류 largeSize 400
    @Test
    @DisplayName("페이징 오류 largeSize 400")
    void largeSize() throws Exception {
        error(get(LIST + "?size=101"), 400, "INVALID_INPUT");
        verifyNoInteractions(reviewService);
    }

    // 28. 페이징 오류 overflow 400
    @Test
    @DisplayName("페이징 오류 overflow 400")
    void overflow() throws Exception {
        error(get(LIST + "?page=2147483647&size=2"), 400, "INVALID_INPUT");
        verifyNoInteractions(reviewService);
    }

    // 29. 페이징 오류 nonNumeric 400
    @Test
    @DisplayName("페이징 오류 nonNumeric 400")
    void nonNumeric() throws Exception {
        error(get(LIST + "?page=abc"), 400, "INVALID_INPUT");
        verifyNoInteractions(reviewService);
    }

    // 30. 사용자 지정 페이지와 최신순 정렬
    @Test
    @DisplayName("사용자 지정 페이지와 최신순 정렬")
    void customPage() throws Exception {
        Pageable page = PageRequest.of(2, 5, PAGE.getSort());
        when(reviewService.getPublicReviews(BOOK, page)).thenReturn(Page.empty(page));
        mvc.perform(get(LIST).param("page", "2").param("size", "5")).andExpect(status().isOk());
        verify(reviewService).getPublicReviews(BOOK, page);
    }

    // 31. 작성 예외 PURCHASE_REQUIRED 403
    @Test
    @DisplayName("작성 예외 PURCHASE_REQUIRED 403")
    void createPURCHASE_REQUIRED() throws Exception {
        when(reviewService.createReview(eq(BOOK), eq(MEMBER), any())).thenThrow(new CustomException(ErrorCode.PURCHASE_REQUIRED));
        error(auth(json(post(LIST), CREATE), "USER"), 403, "PURCHASE_REQUIRED");
    }

    // 32. 작성 예외 FORBIDDEN 403
    @Test
    @DisplayName("작성 예외 FORBIDDEN 403")
    void createFORBIDDEN() throws Exception {
        when(reviewService.createReview(eq(BOOK), eq(MEMBER), any())).thenThrow(new CustomException(ErrorCode.FORBIDDEN));
        error(auth(json(post(LIST), CREATE), "USER"), 403, "FORBIDDEN");
    }

    // 33. 작성 예외 INVALID_INPUT 400
    @Test
    @DisplayName("작성 예외 INVALID_INPUT 400")
    void createINVALID_INPUT() throws Exception {
        when(reviewService.createReview(eq(BOOK), eq(MEMBER), any())).thenThrow(new CustomException(ErrorCode.INVALID_INPUT));
        error(auth(json(post(LIST), CREATE), "USER"), 400, "INVALID_INPUT");
    }

    // 34. 작성 예외 BOOK_NOT_FOUND 404
    @Test
    @DisplayName("작성 예외 BOOK_NOT_FOUND 404")
    void createBOOK_NOT_FOUND() throws Exception {
        when(reviewService.createReview(eq(BOOK), eq(MEMBER), any())).thenThrow(new CustomException(ErrorCode.BOOK_NOT_FOUND));
        error(auth(json(post(LIST), CREATE), "USER"), 404, "BOOK_NOT_FOUND");
    }

    // 35. 작성 예외 DUPLICATE_REVIEW 409
    @Test
    @DisplayName("작성 예외 DUPLICATE_REVIEW 409")
    void createDUPLICATE_REVIEW() throws Exception {
        when(reviewService.createReview(eq(BOOK), eq(MEMBER), any())).thenThrow(new CustomException(ErrorCode.DUPLICATE_REVIEW));
        error(auth(json(post(LIST), CREATE), "USER"), 409, "DUPLICATE_REVIEW");
    }

    // 36. 수정 예외 FORBIDDEN
    @Test
    @DisplayName("수정 예외 FORBIDDEN")
    void updateFORBIDDEN() throws Exception {
        when(reviewService.updateReview(eq(REVIEW), eq(MEMBER), any())).thenThrow(new CustomException(ErrorCode.FORBIDDEN));
        error(auth(json(patch(DETAIL), UPDATE), "USER"), 403, "FORBIDDEN");
    }

    // 37. 삭제 예외 FORBIDDEN
    @Test
    @DisplayName("삭제 예외 FORBIDDEN")
    void deleteFORBIDDEN() throws Exception {
        doThrow(new CustomException(ErrorCode.FORBIDDEN)).when(reviewService).deleteReview(REVIEW, MEMBER, false);
        error(auth(delete(DETAIL), "USER"), 403, "FORBIDDEN");
    }

    // 38. 수정 예외 REVIEW_NOT_FOUND
    @Test
    @DisplayName("수정 예외 REVIEW_NOT_FOUND")
    void updateREVIEW_NOT_FOUND() throws Exception {
        when(reviewService.updateReview(eq(REVIEW), eq(MEMBER), any())).thenThrow(new CustomException(ErrorCode.REVIEW_NOT_FOUND));
        error(auth(json(patch(DETAIL), UPDATE), "USER"), 404, "REVIEW_NOT_FOUND");
    }

    // 39. 삭제 예외 REVIEW_NOT_FOUND
    @Test
    @DisplayName("삭제 예외 REVIEW_NOT_FOUND")
    void deleteREVIEW_NOT_FOUND() throws Exception {
        doThrow(new CustomException(ErrorCode.REVIEW_NOT_FOUND)).when(reviewService).deleteReview(REVIEW, MEMBER, false);
        error(auth(delete(DETAIL), "USER"), 404, "REVIEW_NOT_FOUND");
    }

    // 40. 공개 상세 없는 리뷰 404
    @Test
    @DisplayName("공개 상세 없는 리뷰 404")
    void missingDetail() throws Exception {
        when(reviewService.getPublicReview(REVIEW)).thenThrow(new CustomException(ErrorCode.REVIEW_NOT_FOUND));
        error(get(DETAIL), 404, "REVIEW_NOT_FOUND");
    }

    // 41. 공개 목록 없는 교재 404
    @Test
    @DisplayName("공개 목록 없는 교재 404")
    void missingBook() throws Exception {
        when(reviewService.getPublicReviews(BOOK, PAGE)).thenThrow(new CustomException(ErrorCode.BOOK_NOT_FOUND));
        error(get(LIST), 404, "BOOK_NOT_FOUND");
    }

    // 42. 잘못된 JWT 인증 401
    @Test
    @DisplayName("잘못된 JWT 인증 401")
    void invalidToken() throws Exception {
        error(get(MY).header("Authorization", "Bearer invalid-token"), 401, "UNAUTHORIZED");
        verifyNoInteractions(reviewService);
    }

    @Test
    @DisplayName("43. 리뷰 ID 타입 오류")
    void invalidReviewId() throws Exception {
        error(get("/api/reviews/abc"), 400, "INVALID_INPUT");
        verifyNoInteractions(reviewService);
    }

    @Test
    @DisplayName("44. 교재 ID 타입 오류")
    void invalidBookId() throws Exception {
        error(get("/api/books/abc/reviews"), 400, "INVALID_INPUT");
        verifyNoInteractions(reviewService);
    }

    @Test
    @DisplayName("45. 페이지 크기 타입 오류")
    void invalidSizeType() throws Exception {
        error(get(LIST).param("size", "abc"), 400, "INVALID_INPUT");
        verifyNoInteractions(reviewService);
    }

    @Test
    @DisplayName("46. 페이지 정수 범위 초과")
    void pageIntegerOverflow() throws Exception {
        error(get(LIST).param("page", "2147483648"), 400, "INVALID_INPUT");
        verifyNoInteractions(reviewService);
    }

    @Test
    @DisplayName("47. 별점 문자열 입력 오류")
    void invalidRatingType() throws Exception {
        error(auth(json(post(LIST), "{\"orderItemId\":33,\"rating\":\"abc\",\"content\":\"리뷰\"}"), "USER"), 400, "INVALID_INPUT");
        verifyNoInteractions(reviewService);
    }

    @Test
    @DisplayName("48. 리뷰 내용 4001자 거부 및 메시지 확인")
    void createContentTooLong() throws Exception {
        mvc.perform(auth(json(post(LIST), CREATE.replace("테스트 리뷰", "가".repeat(4001))), "USER"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.message").value("content: 리뷰 내용은 4000자 이하여야 합니다."));
        verifyNoInteractions(reviewService);
    }

    @Test
    @DisplayName("49. 리뷰 내용 4001자 거부 및 메시지 확인")
    void updateContentTooLong() throws Exception {
        mvc.perform(auth(json(patch(DETAIL), UPDATE.replace("수정 리뷰", "가".repeat(4001))), "USER"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.message").value("content: 리뷰 내용은 4000자 이하여야 합니다."));
        verifyNoInteractions(reviewService);
    }

}
