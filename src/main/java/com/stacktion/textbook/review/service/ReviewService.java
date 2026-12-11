package com.stacktion.textbook.review.service;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.order.entity.OrderItem;
import com.stacktion.textbook.order.entity.OrderStatus;
import com.stacktion.textbook.order.repository.OrderItemRepository;
import com.stacktion.textbook.review.dto.MyReviewResponse;
import com.stacktion.textbook.review.dto.PublicReviewResponse;
import com.stacktion.textbook.review.dto.ReviewCreateRequest;
import com.stacktion.textbook.review.dto.ReviewRatingResponse;
import com.stacktion.textbook.review.dto.ReviewResponse;
import com.stacktion.textbook.review.dto.ReviewUpdateRequest;
import com.stacktion.textbook.review.entity.Review;
import com.stacktion.textbook.review.repository.ReviewRepository;

import java.util.Locale;

import lombok.RequiredArgsConstructor;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final OrderItemRepository orderItemRepository;
    private final BookRepository bookRepository;

    // 리뷰 작성
    @Transactional
    public ReviewResponse createReview(
            Long bookId,
            Long memberId,
            ReviewCreateRequest request
    ) {

        if (request.orderItemId() == null || request.rating() == null) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        OrderItem orderItem = orderItemRepository
                .findDetailById(request.orderItemId())
                .orElseThrow(() ->
                        new CustomException(ErrorCode.PURCHASE_REQUIRED));

        if (!orderItem.getOrder().getMember().getId().equals(memberId)) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }

        // URL의 교재 ID와 주문 상품의 교재 ID 일치 검증
        if (!orderItem.getBook().getId().equals(bookId)) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        if (orderItem.getOrder().getStatus() != OrderStatus.PAID) {
            throw new CustomException(ErrorCode.PURCHASE_REQUIRED);
        }

        // 판매 중지 교재 신규 리뷰 작성 제한
        if (orderItem.getBook().getStatus() == Book.Status.INACTIVE) {
            throw new CustomException(ErrorCode.BOOK_NOT_FOUND);
        }

        if (reviewRepository.existsByOrderItem_Id(request.orderItemId())) {
            throw new CustomException(ErrorCode.DUPLICATE_REVIEW);
        }

        Review review;

        try {
            review = Review.create(
                    orderItem,
                    request.rating(),
                    request.content()
            );
        } catch (IllegalArgumentException e) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        try {
            Review savedReview = reviewRepository.saveAndFlush(review);
            return ReviewResponse.from(savedReview);

        } catch (DataIntegrityViolationException e) {

            if (isDuplicateReviewConstraint(e)) {
                throw new CustomException(ErrorCode.DUPLICATE_REVIEW);
            }

            throw e;
        }
    }

    // 교재별 공개 리뷰 목록 조회
    public Page<PublicReviewResponse> getPublicReviews(
            Long bookId,
            Pageable pageable
    ) {

        validatePublicBook(bookId);

        return reviewRepository.findPublicReviews(
                bookId,
                Book.Status.INACTIVE,
                OrderStatus.PAID,
                pageable
        ).map(PublicReviewResponse::from);
    }

    // 공개 리뷰 상세 조회
    public PublicReviewResponse getPublicReview(Long reviewId) {

        Review review = reviewRepository.findPublicReviewById(
                reviewId,
                Book.Status.INACTIVE,
                OrderStatus.PAID
        ).orElseThrow(() ->
                new CustomException(ErrorCode.REVIEW_NOT_FOUND));

        return PublicReviewResponse.from(review);
    }

    // 로그인 회원의 리뷰 목록 조회
    public Page<MyReviewResponse> getMyReviews(
            Long memberId,
            Pageable pageable
    ) {

        return reviewRepository.findMyReviews(
                memberId,
                pageable
        ).map(MyReviewResponse::from);
    }

    // 교재 평균 별점 및 리뷰 수 조회
    public ReviewRatingResponse getRatingSummary(Long bookId) {

        validatePublicBook(bookId);

        ReviewRepository.RatingSummary summary =
                reviewRepository.findRatingSummary(
                        bookId,
                        Book.Status.INACTIVE,
                        OrderStatus.PAID
                );

        Double averageRating = summary.getAverageRating();
        long reviewCount = summary.getReviewCount();

        // 리뷰가 없으면 평균 별점 null 유지
        if (averageRating != null) {
            averageRating = Math.round(averageRating * 10) / 10.0;
        }

        return new ReviewRatingResponse(
                bookId,
                averageRating,
                reviewCount
        );
    }

    // 리뷰 수정: 작성자만 허용
    @Transactional
    public ReviewResponse updateReview(
            Long reviewId,
            Long memberId,
            ReviewUpdateRequest request
    ) {

        Review review = findReviewForModification(reviewId);

        if (!review.getMember().getId().equals(memberId)) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }

        if (request.rating() == null) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        try {
            review.update(
                    request.rating(),
                    request.content()
            );
        } catch (IllegalArgumentException e) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        // 변경 감지 및 수정 시각 반영
        reviewRepository.flush();

        return ReviewResponse.from(review);
    }

    // 리뷰 삭제: 작성자 또는 관리자 허용
    @Transactional
    public void deleteReview(
            Long reviewId,
            Long memberId,
            boolean isAdmin
    ) {

        Review review = findReviewForModification(reviewId);

        boolean isOwner =
                review.getMember().getId().equals(memberId);

        if (!isOwner && !isAdmin) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }

        reviewRepository.delete(review);
    }

    // 수정·삭제 대상 리뷰 조회
    private Review findReviewForModification(Long reviewId) {

        return reviewRepository.findReviewForModification(reviewId)
                .orElseThrow(() ->
                        new CustomException(ErrorCode.REVIEW_NOT_FOUND));
    }

    // 공개 조회 가능한 교재인지 확인
    private void validatePublicBook(Long bookId) {

        bookRepository.findByIdAndStatusNot(
                bookId,
                Book.Status.INACTIVE
        ).orElseThrow(() ->
                new CustomException(ErrorCode.BOOK_NOT_FOUND));
    }

    // 주문 상품별 리뷰 중복 제약조건 위반 확인
    private boolean isDuplicateReviewConstraint(Throwable exception) {

        Throwable cause = exception;

        while (cause != null) {

            if (cause instanceof ConstraintViolationException violation) {

                String constraintName = violation.getConstraintName();

                if (constraintName != null
                        && constraintName.toLowerCase(Locale.ROOT)
                                .contains("uk_reviews_order_item")) {

                    return true;
                }
            }

            cause = cause.getCause();
        }

        return false;
    }
}