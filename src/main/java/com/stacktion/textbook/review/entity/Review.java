package com.stacktion.textbook.review.entity;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.global.entity.BaseTimeEntity;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.order.entity.OrderItem;

import jakarta.persistence.*;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import org.hibernate.annotations.Check;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
        name = "reviews",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_reviews_order_item",
                        columnNames = "order_item_id"
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Check(constraints = "rating BETWEEN 1 AND 5")
public class Review extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "review_id")
    private Long id;

    // 리뷰 대상 교재
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "book_id",
            nullable = false,
            updatable = false
    )
    private Book book;

    // 리뷰 작성 회원
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "member_id",
            nullable = false,
            updatable = false
    )
    private Member member;

    // 주문 상품별 리뷰 1개: 명시적 UNIQUE 제약조건으로 보장
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "order_item_id",
            nullable = false,
            updatable = false
    )
    private OrderItem orderItem;

    // 별점: 1~5
    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(nullable = false)
    private int rating;

    // 리뷰 내용
    @Column(nullable = false, length = 4000)
    private String content;

    // 리뷰 생성
    public static Review create(
            OrderItem orderItem,
            int rating,
            String content
    ) {
        if (orderItem == null) {
            throw new IllegalArgumentException(
                    "주문 상품 정보는 필수입니다."
            );
        }

        validateReview(rating, content);

        Review review = new Review();

        review.orderItem = orderItem;
        review.book = orderItem.getBook();
        review.member = orderItem.getOrder().getMember();
        review.rating = rating;
        review.content = content;

        return review;
    }

    // 리뷰 수정
    public void update(int rating, String content) {

        validateReview(rating, content);

        this.rating = rating;
        this.content = content;
    }

    // 리뷰 공통 입력값 검증
    private static void validateReview(
            int rating,
            String content
    ) {
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException(
                    "별점은 1점 이상 5점 이하여야 합니다."
            );
        }

        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException(
                    "리뷰 내용은 필수입니다."
            );
        }

        if (content.length() > 4000) {
            throw new IllegalArgumentException(
                    "리뷰 내용은 4000자 이하여야 합니다."
            );
        }
    }
}