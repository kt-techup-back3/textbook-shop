package com.stacktion.textbook.review.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.review.entity.Review;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

class ReviewDtoTest {
    private static ValidatorFactory factory;
    private static Validator validator;
    private static final LocalDateTime TIME = LocalDateTime.of(2026, 12, 12, 12, 30);

    @BeforeAll
    static void setup() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void cleanup() {
        if (factory != null) factory.close();
    }

    private void invalid(Object request, String field) {
        assertThat(validator.validate(request)).anyMatch(v -> v.getPropertyPath().toString().equals(field));
    }

    @Test @DisplayName("01. 작성 요청 주문 상품 ID 검증")
    void validatesOrderItemId() {
        for (Long id : new Long[]{null, 0L, -1L}) invalid(new ReviewCreateRequest(id, 3, "리뷰"), "orderItemId");
    }

    @Test @DisplayName("02. 작성 및 수정 요청 별점 검증")
    void validatesRatings() {
        for (Integer rating : new Integer[]{null, 0, 6}) {
            invalid(new ReviewCreateRequest(1L, rating, "리뷰"), "rating");
            invalid(new ReviewUpdateRequest(rating, "리뷰"), "rating");
        }
    }

    @Test @DisplayName("03. 작성 및 수정 요청 내용 검증")
    void validatesContent() {
        for (String content : new String[]{null, "", " \t", "가".repeat(4001)}) {
            invalid(new ReviewCreateRequest(1L, 3, content), "content");
            invalid(new ReviewUpdateRequest(3, content), "content");
        }
    }

    @Test @DisplayName("04. 작성 및 수정 요청 경계값 허용")
    void acceptsBoundaries() {
        for (int rating : new int[]{1, 5}) {
            assertThat(validator.validate(new ReviewCreateRequest(1L, rating, "가".repeat(4000)))).isEmpty();
            assertThat(validator.validate(new ReviewUpdateRequest(rating, "가".repeat(4000)))).isEmpty();
        }
    }

    private Review review(String name) {
        Review review = mock(Review.class);
        Book book = mock(Book.class);
        Member member = mock(Member.class);
        when(review.getId()).thenReturn(44L);
        when(review.getBook()).thenReturn(book);
        when(book.getId()).thenReturn(11L);
        when(book.getTitle()).thenReturn("Java 교재");
        when(review.getMember()).thenReturn(member);
        when(member.getName()).thenReturn(name);
        when(review.getRating()).thenReturn(5);
        when(review.getContent()).thenReturn("리뷰");
        when(review.getCreatedAt()).thenReturn(TIME);
        when(review.getUpdatedAt()).thenReturn(TIME.plusMinutes(1));
        return review;
    }

    @Test @DisplayName("05. 일반 이름 및 앞뒤 공백 마스킹")
    void masksName() {
        assertThat(PublicReviewResponse.from(review("  홍길동  ")).authorName()).isEqualTo("홍**");
    }

    @Test @DisplayName("06. 한 글자 이름 마스킹")
    void masksSingleCharacter() {
        assertThat(PublicReviewResponse.from(review("김")).authorName()).isEqualTo("*");
    }

    @Test @DisplayName("07. 누락된 이름은 익명 처리")
    void masksMissingName() {
        for (String name : new String[]{null, "", " \t"}) {
            assertThat(PublicReviewResponse.from(review(name)).authorName()).isEqualTo("익명");
        }
    }

    @Test @DisplayName("08. 유니코드 코드포인트 단위 마스킹")
    void masksUnicodeName() {
        assertThat(PublicReviewResponse.from(review("😀가")).authorName()).isEqualTo("😀*");
        assertThat(PublicReviewResponse.from(review("😀")).authorName()).isEqualTo("*");
    }

    @Test @DisplayName("09. 공개 및 본인 리뷰 응답 필드 변환")
    void mapsResponses() {
        Review review = review("홍길동");
        assertThat(PublicReviewResponse.from(review)).isEqualTo(new PublicReviewResponse(44L, 11L, "홍**", 5, "리뷰", TIME, TIME.plusMinutes(1)));
        assertThat(MyReviewResponse.from(review)).isEqualTo(new MyReviewResponse(44L, 11L, "Java 교재", 5, "리뷰", TIME, TIME.plusMinutes(1)));
    }

    @Test @DisplayName("10. 중간 페이지 메타데이터 변환")
    void mapsMiddlePage() {
        Page<String> page = new PageImpl<>(List.of("a", "b"), PageRequest.of(1, 2), 6);
        assertThat(ReviewPageResponse.from(page)).isEqualTo(new ReviewPageResponse<>(List.of("a", "b"), 1, 2, 6, 3, false, false));
    }

    @Test @DisplayName("11. 빈 페이지 메타데이터 변환")
    void mapsEmptyPage() {
        assertThat(ReviewPageResponse.from(Page.<String>empty(PageRequest.of(0, 20))))
                .isEqualTo(new ReviewPageResponse<>(List.of(), 0, 20, 0, 0, true, true));
    }

    @Test
    @DisplayName("12. UTF-16 길이 기준 요청 내용 제한")
    void validatesSupplementaryCharacterLength() {
        String emoji = "\uD83D\uDE00";
        assertThat(validator.validate(new ReviewCreateRequest(1L, 3, emoji.repeat(2000)))).isEmpty();
        assertThat(validator.validate(new ReviewUpdateRequest(3, emoji.repeat(2000)))).isEmpty();
        invalid(new ReviewCreateRequest(1L, 3, emoji.repeat(2001)), "content");
        invalid(new ReviewUpdateRequest(3, emoji.repeat(2001)), "content");
    }

    @Test
    @DisplayName("13. 작성 및 수정 요청 검증 메시지")
    void validatesMessages() {
        for (Object request : List.of(new ReviewCreateRequest(1L, 0, " "), new ReviewUpdateRequest(0, " "))) {
            assertThat(validator.validate(request)).anyMatch(v -> v.getPropertyPath().toString().equals("rating")
                    && v.getMessage().equals("별점은 1점 이상이어야 합니다."));
            assertThat(validator.validate(request)).anyMatch(v -> v.getPropertyPath().toString().equals("content")
                    && v.getMessage().equals("리뷰 내용은 필수입니다."));
        }
        for (Object request : List.of(new ReviewCreateRequest(1L, 6, "리뷰"), new ReviewUpdateRequest(6, "리뷰"))) {
            assertThat(validator.validate(request)).anyMatch(v -> v.getPropertyPath().toString().equals("rating")
                    && v.getMessage().equals("별점은 5점 이하여야 합니다."));
        }
    }

}
