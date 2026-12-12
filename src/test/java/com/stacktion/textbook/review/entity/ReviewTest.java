package com.stacktion.textbook.review.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.order.entity.Order;
import com.stacktion.textbook.order.entity.OrderItem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

class ReviewTest {
    private final Book book = mock(Book.class);
    private final Member member = mock(Member.class);

    private OrderItem item() {
        OrderItem item = mock(OrderItem.class);
        Order order = mock(Order.class);
        when(item.getBook()).thenReturn(book);
        when(item.getOrder()).thenReturn(order);
        when(order.getMember()).thenReturn(member);
        return item;
    }

    @Test @DisplayName("01. 주문 상품에서 교재와 회원을 결정")
    void derivesAssociations() {
        OrderItem item = item();
        Review review = Review.create(item, 5, "리뷰");
        assertThat(review.getOrderItem()).isSameAs(item);
        assertThat(review.getBook()).isSameAs(book);
        assertThat(review.getMember()).isSameAs(member);
    }

    @Test @DisplayName("02. 주문 상품 누락 거부")
    void rejectsNullItem() {
        assertThatThrownBy(() -> Review.create(null, 5, "리뷰"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test @DisplayName("03. 별점 경계값 허용")
    void acceptsRatingBoundaries() {
        assertThat(Review.create(item(), 1, "리뷰").getRating()).isEqualTo(1);
        assertThat(Review.create(item(), 5, "리뷰").getRating()).isEqualTo(5);
    }

    @Test @DisplayName("04. 범위 밖 별점 거부")
    void rejectsInvalidRatings() {
        for (int rating : new int[]{0, 6}) {
            assertThatThrownBy(() -> Review.create(item(), rating, "리뷰"))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test @DisplayName("05. null 및 공백 내용 거부")
    void rejectsBlankContent() {
        for (String content : new String[]{null, "", " \t\n"}) {
            assertThatThrownBy(() -> Review.create(item(), 3, content))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test @DisplayName("06. 내용 4000자 허용 및 4001자 거부")
    void checksContentLength() {
        assertThat(Review.create(item(), 3, "가".repeat(4000)).getContent()).hasSize(4000);
        assertThatThrownBy(() -> Review.create(item(), 3, "가".repeat(4001)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test @DisplayName("07. 수정 시 연관관계와 원문 공백 유지")
    void updatesReview() {
        OrderItem item = item();
        Review review = Review.create(item, 3, "기존");
        review.update(5, " 수정 내용 ");
        assertThat(review.getRating()).isEqualTo(5);
        assertThat(review.getContent()).isEqualTo(" 수정 내용 ");
        assertThat(review.getOrderItem()).isSameAs(item);
        assertThat(review.getBook()).isSameAs(book);
        assertThat(review.getMember()).isSameAs(member);
    }

    @Test @DisplayName("08. 수정 실패 시 기존 별점과 내용 유지")
    void preservesValuesOnFailure() {
        Review review = Review.create(item(), 3, "기존");
        for (String content : new String[]{null, "", " ", "가".repeat(4001)}) {
            assertThatThrownBy(() -> review.update(5, content)).isInstanceOf(IllegalArgumentException.class);
            assertThat(review.getRating()).isEqualTo(3);
            assertThat(review.getContent()).isEqualTo("기존");
        }
        for (int rating : new int[]{0, 6}) {
            assertThatThrownBy(() -> review.update(rating, "변경")).isInstanceOf(IllegalArgumentException.class);
            assertThat(review.getRating()).isEqualTo(3);
            assertThat(review.getContent()).isEqualTo("기존");
        }
    }

    @Test
    @DisplayName("09. UTF-16 길이 기준 내용 제한")
    void checksSupplementaryCharacterLength() {
        String emoji = "\uD83D\uDE00";
        assertThat(Review.create(item(), 3, emoji.repeat(2000)).getContent()).hasSize(4000);
        assertThatThrownBy(() -> Review.create(item(), 3, emoji.repeat(2001)))
                .isInstanceOf(IllegalArgumentException.class);
    }

}
