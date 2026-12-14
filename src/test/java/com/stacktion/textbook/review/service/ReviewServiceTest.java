package com.stacktion.textbook.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;
import java.sql.SQLException;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.order.entity.Order;
import com.stacktion.textbook.order.entity.OrderItem;
import com.stacktion.textbook.order.entity.OrderStatus;
import com.stacktion.textbook.order.repository.OrderItemRepository;
import com.stacktion.textbook.review.dto.*;
import com.stacktion.textbook.review.entity.Review;
import com.stacktion.textbook.review.repository.ReviewRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.*;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {
    @Mock private ReviewRepository reviewRepository;
    @Mock private OrderItemRepository orderItemRepository;
    @Mock private BookRepository bookRepository;
    @InjectMocks private ReviewService reviewService;

    private static final long BOOK = 11L, MEMBER = 22L, ITEM = 33L, REVIEW = 44L;
    private static final Pageable PAGE = PageRequest.of(0, 20, Sort.by(
            Sort.Order.desc("createdAt"), Sort.Order.desc("id")));

    private OrderItem item(Book.Status status, OrderStatus orderStatus) {
        Member member = new Member("user@test.com", "password", "테스트 회원", "USER");
        ReflectionTestUtils.setField(member, "id", MEMBER);
        Book book = new Book("Java 입문", "저자", "출판사", null, "BACKEND",
                "설명", 28000, status == Book.Status.SOLD_OUT ? 0 : 10, null, status);
        ReflectionTestUtils.setField(book, "id", BOOK);
        Order order = Order.create(member);
        order.addItem(book, 1);
        if (orderStatus != OrderStatus.PENDING_PAYMENT) order.markPaid();
        if (orderStatus == OrderStatus.CANCELLED) order.markCancelled();
        OrderItem item = order.getOrderItems().get(0);
        ReflectionTestUtils.setField(item, "id", ITEM);
        return item;
    }

    private OrderItem purchase() { return item(Book.Status.ON_SALE, OrderStatus.PAID); }
    private Review review() {
        Review review = Review.create(purchase(), 5, "기존 리뷰");
        ReflectionTestUtils.setField(review, "id", REVIEW);
        return review;
    }
    private void stubPurchase(OrderItem item) {
        when(orderItemRepository.findDetailById(ITEM)).thenReturn(Optional.of(item));
    }
    private void stubTarget(Review review) {
        when(reviewRepository.findReviewForModification(REVIEW)).thenReturn(Optional.of(review));
    }
    private void stubBook() {
        when(bookRepository.findByIdAndStatusNot(BOOK, Book.Status.INACTIVE))
                .thenReturn(Optional.of(purchase().getBook()));
    }
    private ReviewCreateRequest request() { return new ReviewCreateRequest(ITEM, 5, "리뷰 내용"); }
    private void assertError(ErrorCode code, Runnable action) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }
    private DataIntegrityViolationException violation(String name) {
        return new DataIntegrityViolationException("constraint", new ConstraintViolationException(
                "constraint", new SQLException("duplicate", "23000"), name));
    }

    // 01. 결제 완료 주문 상품의 리뷰 작성
    @Test
    @DisplayName("결제 완료 주문 상품의 리뷰 작성")
    void createsReview() {
        stubPurchase(purchase());
        when(reviewRepository.saveAndFlush(any(Review.class))).thenAnswer(i -> {
            Review saved = i.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", REVIEW);
            assertThat(saved.getMember().getId()).isEqualTo(MEMBER);
            assertThat(saved.getOrderItem().getId()).isEqualTo(ITEM);
            return saved;
        });
        ReviewResponse result = reviewService.createReview(BOOK, MEMBER, request());
        assertThat(result.reviewId()).isEqualTo(REVIEW);
        assertThat(result.bookId()).isEqualTo(BOOK);
        assertThat(result.rating()).isEqualTo(5);
        assertThat(result.content()).isEqualTo("리뷰 내용");
        verify(reviewRepository).existsByOrderItem_Id(ITEM);
        verify(reviewRepository).saveAndFlush(any(Review.class));
    }

    // 02. 주문 상품 ID 누락
    @Test
    @DisplayName("주문 상품 ID 누락")
    void nullItem() {
        assertError(ErrorCode.INVALID_INPUT, () -> reviewService.createReview(BOOK, MEMBER, new ReviewCreateRequest(null, 5, "내용")));
        verifyNoInteractions(orderItemRepository, reviewRepository, bookRepository);
    }

    // 03. 별점 누락
    @Test
    @DisplayName("별점 누락")
    void nullRating() {
        assertError(ErrorCode.INVALID_INPUT, () -> reviewService.createReview(BOOK, MEMBER, new ReviewCreateRequest(ITEM, null, "내용")));
        verifyNoInteractions(orderItemRepository, reviewRepository, bookRepository);
    }

    // 04. 주문 상품 없음
    @Test
    @DisplayName("주문 상품 없음")
    void missingPurchase() {
        when(orderItemRepository.findDetailById(ITEM)).thenReturn(Optional.empty());
        assertError(ErrorCode.PURCHASE_REQUIRED, () -> reviewService.createReview(BOOK, MEMBER, request()));
        verifyNoInteractions(reviewRepository);
    }

    // 05. 타인 주문 접근 거부
    @Test
    @DisplayName("타인 주문 접근 거부")
    void foreignPurchase() {
        stubPurchase(purchase());
        assertError(ErrorCode.FORBIDDEN, () -> reviewService.createReview(BOOK, 99L, request()));
        verifyNoInteractions(reviewRepository);
    }

    // 06. 타인 주문과 교재 불일치 시 권한 검증 우선
    @Test
    @DisplayName("타인 주문과 교재 불일치 시 권한 검증 우선")
    void ownershipFirst() {
        stubPurchase(purchase());
        assertError(ErrorCode.FORBIDDEN, () -> reviewService.createReview(99L, 98L, request()));
        verifyNoInteractions(reviewRepository);
    }

    // 07. 주문 상품과 교재 불일치
    @Test
    @DisplayName("주문 상품과 교재 불일치")
    void wrongBook() {
        stubPurchase(purchase());
        assertError(ErrorCode.INVALID_INPUT, () -> reviewService.createReview(99L, MEMBER, request()));
        verifyNoInteractions(reviewRepository);
    }

    // 08. 결제 대기 주문 거부
    @Test
    @DisplayName("결제 대기 주문 거부")
    void pending() {
        stubPurchase(item(Book.Status.ON_SALE, OrderStatus.PENDING_PAYMENT));
        assertError(ErrorCode.PURCHASE_REQUIRED, () -> reviewService.createReview(BOOK, MEMBER, request()));
        verifyNoInteractions(reviewRepository);
    }

    // 09. 취소 주문 거부
    @Test
    @DisplayName("취소 주문 거부")
    void cancelled() {
        stubPurchase(item(Book.Status.ON_SALE, OrderStatus.CANCELLED));
        assertError(ErrorCode.PURCHASE_REQUIRED, () -> reviewService.createReview(BOOK, MEMBER, request()));
        verifyNoInteractions(reviewRepository);
    }

    // 10. 판매 중지 교재 작성 거부
    @Test
    @DisplayName("판매 중지 교재 작성 거부")
    void inactive() {
        stubPurchase(item(Book.Status.INACTIVE, OrderStatus.PAID));
        assertError(ErrorCode.BOOK_NOT_FOUND, () -> reviewService.createReview(BOOK, MEMBER, request()));
        verifyNoInteractions(reviewRepository);
    }

    // 11. 품절 교재 구매자는 작성 가능
    @Test
    @DisplayName("품절 교재 구매자는 작성 가능")
    void soldOut() {
        stubPurchase(item(Book.Status.SOLD_OUT, OrderStatus.PAID));
        when(reviewRepository.saveAndFlush(any(Review.class))).thenAnswer(i -> i.getArgument(0));
        assertThat(reviewService.createReview(BOOK, MEMBER, request()).rating()).isEqualTo(5);
    }

    // 12. 이미 작성된 주문 상품 거부
    @Test
    @DisplayName("이미 작성된 주문 상품 거부")
    void duplicate() {
        stubPurchase(purchase());
        when(reviewRepository.existsByOrderItem_Id(ITEM)).thenReturn(true);
        assertError(ErrorCode.DUPLICATE_REVIEW, () -> reviewService.createReview(BOOK, MEMBER, request()));
        verify(reviewRepository, never()).saveAndFlush(any());
    }

    // 13. 별점 하한 위반
    @Test
    @DisplayName("별점 하한 위반")
    void lowRating() {
        stubPurchase(purchase());
        assertError(ErrorCode.INVALID_INPUT, () -> reviewService.createReview(BOOK, MEMBER, new ReviewCreateRequest(ITEM, 0, "내용")));
        verify(reviewRepository, never()).saveAndFlush(any());
    }

    // 14. 별점 상한 위반
    @Test
    @DisplayName("별점 상한 위반")
    void highRating() {
        stubPurchase(purchase());
        assertError(ErrorCode.INVALID_INPUT, () -> reviewService.createReview(BOOK, MEMBER, new ReviewCreateRequest(ITEM, 6, "내용")));
        verify(reviewRepository, never()).saveAndFlush(any());
    }

    // 15. 공백 내용 거부
    @Test
    @DisplayName("공백 내용 거부")
    void blankContent() {
        stubPurchase(purchase());
        assertError(ErrorCode.INVALID_INPUT, () -> reviewService.createReview(BOOK, MEMBER, new ReviewCreateRequest(ITEM, 5, "  ")));
        verify(reviewRepository, never()).saveAndFlush(any());
    }

    // 16. 내용 길이 초과
    @Test
    @DisplayName("내용 길이 초과")
    void longContent() {
        stubPurchase(purchase());
        assertError(ErrorCode.INVALID_INPUT, () -> reviewService.createReview(BOOK, MEMBER, new ReviewCreateRequest(ITEM, 5, "a".repeat(4001))));
        verify(reviewRepository, never()).saveAndFlush(any());
    }

    // 17. 명시적 UNIQUE 위반은 중복 리뷰로 변환
    @Test
    @DisplayName("명시적 UNIQUE 위반은 중복 리뷰로 변환")
    void namedDuplicate() {
        stubPurchase(purchase());
        DataIntegrityViolationException failure = violation("uk_reviews_order_item");
        when(reviewRepository.saveAndFlush(any(Review.class))).thenThrow(failure);
        assertError(ErrorCode.DUPLICATE_REVIEW, () -> reviewService.createReview(BOOK, MEMBER, request()));
    }

    // 18. 테이블 접두사 및 대문자 제약 이름 처리
    @Test
    @DisplayName("테이블 접두사 및 대문자 제약 이름 처리")
    void qualifiedDuplicate() {
        stubPurchase(purchase());
        DataIntegrityViolationException failure = violation("reviews.UK_REVIEWS_ORDER_ITEM");
        when(reviewRepository.saveAndFlush(any(Review.class))).thenThrow(failure);
        assertError(ErrorCode.DUPLICATE_REVIEW, () -> reviewService.createReview(BOOK, MEMBER, request()));
    }

    // 19. 다른 제약조건 위반은 원본 예외 유지
    @Test
    @DisplayName("다른 제약조건 위반은 원본 예외 유지")
    void otherConstraint() {
        stubPurchase(purchase());
        DataIntegrityViolationException failure = violation("fk_reviews_book");
        when(reviewRepository.saveAndFlush(any(Review.class))).thenThrow(failure);
        assertThatThrownBy(() -> reviewService.createReview(BOOK, MEMBER, request())).isSameAs(failure);
    }

    // 20. 제약조건 이름 누락 시 원본 예외 유지
    @Test
    @DisplayName("제약조건 이름 누락 시 원본 예외 유지")
    void unknownConstraint() {
        stubPurchase(purchase());
        DataIntegrityViolationException failure = violation(null);
        when(reviewRepository.saveAndFlush(any(Review.class))).thenThrow(failure);
        assertThatThrownBy(() -> reviewService.createReview(BOOK, MEMBER, request())).isSameAs(failure);
    }

    // 21. 공개 목록 DTO 및 조회 조건 검증
    @Test
    @DisplayName("공개 목록 DTO 및 조회 조건 검증")
    void publicList() {
        stubBook();
        when(reviewRepository.findPublicReviews(BOOK, Book.Status.INACTIVE, OrderStatus.PAID, PAGE))
                .thenReturn(new PageImpl<>(List.of(review()), PAGE, 1));
        Page<PublicReviewResponse> result = reviewService.getPublicReviews(BOOK, PAGE);
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).authorName()).isEqualTo("테*****");
        assertThat(result.getContent().get(0).reviewId()).isEqualTo(REVIEW);
    }

    // 22. 공개 리뷰 없는 교재 빈 목록
    @Test
    @DisplayName("공개 리뷰 없는 교재 빈 목록")
    void emptyPublicList() {
        stubBook();
        when(reviewRepository.findPublicReviews(BOOK, Book.Status.INACTIVE, OrderStatus.PAID, PAGE)).thenReturn(Page.empty(PAGE));
        assertThat(reviewService.getPublicReviews(BOOK, PAGE).getContent()).isEmpty();
    }

    // 23. 공개 목록 조회 불가 교재
    @Test
    @DisplayName("공개 목록 조회 불가 교재")
    void missingBookList() {
        when(bookRepository.findByIdAndStatusNot(BOOK, Book.Status.INACTIVE)).thenReturn(Optional.empty());
        assertError(ErrorCode.BOOK_NOT_FOUND, () -> reviewService.getPublicReviews(BOOK, PAGE));
        verifyNoInteractions(reviewRepository);
    }

    // 24. 별점 조회 불가 교재
    @Test
    @DisplayName("별점 조회 불가 교재")
    void missingBookRating() {
        when(bookRepository.findByIdAndStatusNot(BOOK, Book.Status.INACTIVE)).thenReturn(Optional.empty());
        assertError(ErrorCode.BOOK_NOT_FOUND, () -> reviewService.getRatingSummary(BOOK));
        verifyNoInteractions(reviewRepository);
    }

    // 25. 공개 상세 DTO 변환
    @Test
    @DisplayName("공개 상세 DTO 변환")
    void publicDetail() {
        when(reviewRepository.findPublicReviewById(REVIEW, Book.Status.INACTIVE, OrderStatus.PAID)).thenReturn(Optional.of(review()));
        assertThat(reviewService.getPublicReview(REVIEW).reviewId()).isEqualTo(REVIEW);
    }

    // 26. 공개 상세 조회 불가
    @Test
    @DisplayName("공개 상세 조회 불가")
    void missingDetail() {
        when(reviewRepository.findPublicReviewById(REVIEW, Book.Status.INACTIVE, OrderStatus.PAID)).thenReturn(Optional.empty());
        assertError(ErrorCode.REVIEW_NOT_FOUND, () -> reviewService.getPublicReview(REVIEW));
    }

    // 27. 본인 리뷰 목록 및 교재명 변환
    @Test
    @DisplayName("본인 리뷰 목록 및 교재명 변환")
    void myList() {
        when(reviewRepository.findMyReviews(MEMBER, PAGE)).thenReturn(new PageImpl<>(List.of(review()), PAGE, 1));
        assertThat(reviewService.getMyReviews(MEMBER, PAGE).getContent().get(0).bookTitle()).isEqualTo("Java 입문");
    }

    // 28. 본인 리뷰 없는 경우 빈 목록
    @Test
    @DisplayName("본인 리뷰 없는 경우 빈 목록")
    void emptyMyList() {
        when(reviewRepository.findMyReviews(MEMBER, PAGE)).thenReturn(Page.empty(PAGE));
        assertThat(reviewService.getMyReviews(MEMBER, PAGE).getContent()).isEmpty();
    }

    // 29. 평균 별점 소수 첫째 자리 반올림
    @Test
    @DisplayName("평균 별점 소수 첫째 자리 반올림")
    void roundRating() {
        stubBook();
        ReviewRepository.RatingSummary summary = mock(ReviewRepository.RatingSummary.class);
        when(summary.getAverageRating()).thenReturn(4.666666);
        when(summary.getReviewCount()).thenReturn(3L);
        when(reviewRepository.findRatingSummary(BOOK, Book.Status.INACTIVE, OrderStatus.PAID)).thenReturn(summary);
        ReviewRatingResponse result = reviewService.getRatingSummary(BOOK);
        assertThat(result.bookId()).isEqualTo(BOOK);
        assertThat(result.averageRating()).isEqualTo(4.7);
        assertThat(result.reviewCount()).isEqualTo(3L);
    }

    // 30. 리뷰 없으면 평균 null 유지
    @Test
    @DisplayName("리뷰 없으면 평균 null 유지")
    void emptyRating() {
        stubBook();
        ReviewRepository.RatingSummary summary = mock(ReviewRepository.RatingSummary.class);
        when(summary.getAverageRating()).thenReturn(null);
        when(summary.getReviewCount()).thenReturn(0L);
        when(reviewRepository.findRatingSummary(BOOK, Book.Status.INACTIVE, OrderStatus.PAID)).thenReturn(summary);
        ReviewRatingResponse result = reviewService.getRatingSummary(BOOK);
        assertThat(result.bookId()).isEqualTo(BOOK);
        assertThat(result.averageRating()).isNull();
        assertThat(result.reviewCount()).isEqualTo(0L);
    }

    // 31. 작성자 리뷰 수정 및 flush
    @Test
    @DisplayName("작성자 리뷰 수정 및 flush")
    void updateOwner() {
        Review target = review();
        stubTarget(target);
        ReviewResponse result = reviewService.updateReview(REVIEW, MEMBER, new ReviewUpdateRequest(3, "수정 내용"));
        assertThat(result.rating()).isEqualTo(3);
        assertThat(target.getContent()).isEqualTo("수정 내용");
        verify(reviewRepository).flush();
    }

    // 32. 타인 리뷰 수정 거부
    @Test
    @DisplayName("타인 리뷰 수정 거부")
    void updateForeign() {
        Review target = review();
        stubTarget(target);
        assertError(ErrorCode.FORBIDDEN, () -> reviewService.updateReview(REVIEW, 99L, new ReviewUpdateRequest(3, "수정")));
        assertThat(target.getRating()).isEqualTo(5);
        assertThat(target.getContent()).isEqualTo("기존 리뷰");
        verify(reviewRepository, never()).flush();
    }

    // 33. 수정 별점 누락
    @Test
    @DisplayName("수정 별점 누락")
    void updateNull() {
        Review target = review();
        stubTarget(target);
        assertError(ErrorCode.INVALID_INPUT, () -> reviewService.updateReview(REVIEW, MEMBER, new ReviewUpdateRequest(null, "수정")));
        assertThat(target.getRating()).isEqualTo(5);
        assertThat(target.getContent()).isEqualTo("기존 리뷰");
        verify(reviewRepository, never()).flush();
    }

    // 34. 수정 별점 범위 위반
    @Test
    @DisplayName("수정 별점 범위 위반")
    void updateInvalid() {
        Review target = review();
        stubTarget(target);
        assertError(ErrorCode.INVALID_INPUT, () -> reviewService.updateReview(REVIEW, MEMBER, new ReviewUpdateRequest(6, "수정")));
        assertThat(target.getRating()).isEqualTo(5);
        assertThat(target.getContent()).isEqualTo("기존 리뷰");
        verify(reviewRepository, never()).flush();
    }

    // 35. 수정 내용 공백 거부
    @Test
    @DisplayName("수정 내용 공백 거부")
    void updateBlank() {
        Review target = review();
        stubTarget(target);
        assertError(ErrorCode.INVALID_INPUT, () -> reviewService.updateReview(REVIEW, MEMBER, new ReviewUpdateRequest(3, " ")));
        assertThat(target.getRating()).isEqualTo(5);
        assertThat(target.getContent()).isEqualTo("기존 리뷰");
        verify(reviewRepository, never()).flush();
    }

    // 36. 존재하지 않는 리뷰 수정 거부
    @Test
    @DisplayName("존재하지 않는 리뷰 수정 거부")
    void updateMissing() {
        when(reviewRepository.findReviewForModification(REVIEW)).thenReturn(Optional.empty());
        assertError(ErrorCode.REVIEW_NOT_FOUND, () -> reviewService.updateReview(REVIEW, MEMBER, new ReviewUpdateRequest(3, "수정")));
    }

    // 37. 작성자 리뷰 삭제
    @Test
    @DisplayName("작성자 리뷰 삭제")
    void deleteOwner() {
        Review target = review();
        stubTarget(target);
        reviewService.deleteReview(REVIEW, MEMBER, false);
        verify(reviewRepository).delete(target);
    }

    // 38. 관리자의 타인 리뷰 삭제
    @Test
    @DisplayName("관리자의 타인 리뷰 삭제")
    void deleteAdmin() {
        Review target = review();
        stubTarget(target);
        reviewService.deleteReview(REVIEW, 99L, true);
        verify(reviewRepository).delete(target);
    }

    // 39. 일반 회원 타인 리뷰 삭제 거부
    @Test
    @DisplayName("일반 회원 타인 리뷰 삭제 거부")
    void deleteForeign() {
        stubTarget(review());
        assertError(ErrorCode.FORBIDDEN, () -> reviewService.deleteReview(REVIEW, 99L, false));
        verify(reviewRepository, never()).delete(any());
    }

    // 40. 존재하지 않는 리뷰 삭제 거부
    @Test
    @DisplayName("존재하지 않는 리뷰 삭제 거부")
    void deleteMissing() {
        when(reviewRepository.findReviewForModification(REVIEW)).thenReturn(Optional.empty());
        assertError(ErrorCode.REVIEW_NOT_FOUND, () -> reviewService.deleteReview(REVIEW, MEMBER, true));
        verify(reviewRepository, never()).delete(any());
    }

    @Test
    @DisplayName("41. 평균 별점 반올림 경계")
    void roundsRatingBoundaries() {
        stubBook();
        ReviewRepository.RatingSummary summary = mock(ReviewRepository.RatingSummary.class);
        when(summary.getAverageRating()).thenReturn(4.25, 4.34);
        when(summary.getReviewCount()).thenReturn(100L);
        when(reviewRepository.findRatingSummary(BOOK, Book.Status.INACTIVE, OrderStatus.PAID)).thenReturn(summary);
        assertThat(reviewService.getRatingSummary(BOOK).averageRating()).isEqualTo(4.3);
        assertThat(reviewService.getRatingSummary(BOOK).averageRating()).isEqualTo(4.3);
    }

    @Test
    @DisplayName("42. 취소 주문 및 판매 중지 교재의 기존 리뷰 수정 허용")
    void updatesHiddenReview() {
        OrderItem item = item(Book.Status.ON_SALE, OrderStatus.CANCELLED);
        item.getBook().deactivate();
        Review target = Review.create(item, 5, "기존 리뷰");
        ReflectionTestUtils.setField(target, "id", REVIEW);
        stubTarget(target);
        ReviewResponse result = reviewService.updateReview(REVIEW, MEMBER, new ReviewUpdateRequest(3, "수정 내용"));
        assertThat(result.rating()).isEqualTo(3);
        assertThat(target.getContent()).isEqualTo("수정 내용");
        verify(reviewRepository).flush();
    }

}
