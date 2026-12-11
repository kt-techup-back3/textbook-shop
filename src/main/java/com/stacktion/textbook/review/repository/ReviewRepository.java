package com.stacktion.textbook.review.repository;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.order.entity.OrderStatus;
import com.stacktion.textbook.review.entity.Review;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ReviewRepository
        extends JpaRepository<Review, Long> {

    // 1. 동일 주문 상품의 리뷰 작성 여부 확인
    boolean existsByOrderItem_Id(Long orderItemId);

    // 2. 교재별 공개 리뷰 목록 조회
    @Query(
            value = """
                    SELECT r FROM Review r
                    JOIN FETCH r.member
                    JOIN FETCH r.book b
                    JOIN FETCH r.orderItem oi
                    JOIN FETCH oi.order o
                    WHERE b.id = :bookId
                    AND b.status <> :excludedStatus
                    AND o.status = :paidStatus
                    """,
            countQuery = """
                    SELECT COUNT(r) FROM Review r
                    JOIN r.book b
                    JOIN r.orderItem oi
                    JOIN oi.order o
                    WHERE b.id = :bookId
                    AND b.status <> :excludedStatus
                    AND o.status = :paidStatus
                    """
    )
    Page<Review> findPublicReviews(
            @Param("bookId") Long bookId,
            @Param("excludedStatus") Book.Status excludedStatus,
            @Param("paidStatus") OrderStatus paidStatus,
            Pageable pageable
    );

    // 3. 공개 리뷰 상세 조회
    @Query("""
            SELECT r FROM Review r
            JOIN FETCH r.member
            JOIN FETCH r.book b
            JOIN FETCH r.orderItem oi
            JOIN FETCH oi.order o
            WHERE r.id = :reviewId
            AND b.status <> :excludedStatus
            AND o.status = :paidStatus
            """)
    Optional<Review> findPublicReviewById(
            @Param("reviewId") Long reviewId,
            @Param("excludedStatus") Book.Status excludedStatus,
            @Param("paidStatus") OrderStatus paidStatus
    );

    // 4. 로그인 회원의 리뷰 목록 조회
    // 취소된 주문 및 판매 중지 교재의 리뷰도 포함
    @Query(
            value = """
                    SELECT r FROM Review r
                    JOIN FETCH r.member m
                    JOIN FETCH r.book
                    JOIN FETCH r.orderItem oi
                    JOIN FETCH oi.order
                    WHERE m.id = :memberId
                    """,
            countQuery = """
                    SELECT COUNT(r) FROM Review r
                    WHERE r.member.id = :memberId
                    """
    )
    Page<Review> findMyReviews(
            @Param("memberId") Long memberId,
            Pageable pageable
    );

    // 5. 수정 및 삭제 대상 리뷰 조회
    // 주문 상태와 작성자 권한은 Service에서 검증
    @Query("""
            SELECT r FROM Review r
            JOIN FETCH r.member
            JOIN FETCH r.book
            JOIN FETCH r.orderItem oi
            JOIN FETCH oi.order
            WHERE r.id = :reviewId
            """)
    Optional<Review> findReviewForModification(
            @Param("reviewId") Long reviewId
    );

    // 6. 교재별 평균 별점 및 리뷰 개수 집계
    @Query("""
            SELECT AVG(r.rating) AS averageRating,
                   COUNT(r) AS reviewCount
            FROM Review r
            JOIN r.book b
            JOIN r.orderItem oi
            JOIN oi.order o
            WHERE b.id = :bookId
            AND b.status <> :excludedStatus
            AND o.status = :paidStatus
            """)
    RatingSummary findRatingSummary(
            @Param("bookId") Long bookId,
            @Param("excludedStatus") Book.Status excludedStatus,
            @Param("paidStatus") OrderStatus paidStatus
    );

    // 평균 별점 집계 결과 Projection
    interface RatingSummary {

        Double getAverageRating();

        Long getReviewCount();
    }
}
