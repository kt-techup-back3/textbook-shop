package com.stacktion.textbook.order.dto;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.order.entity.Order;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class OrderPageResponseTest {

    private static final LocalDateTime CREATED_AT =
            LocalDateTime.of(2026, 12, 10, 10, 30);

    private Member member;
    private Book book;

    @BeforeEach
    void setUp() {
        member = Member.builder()
                .email("order@test.com")
                .password("test-password")
                .name("테스트 회원")
                .role("USER")
                .build();

        ReflectionTestUtils.setField(member, "id", 1L);

        book = new Book(
                "Spring Boot 실전 입문",
                "테스트 저자",
                "테스트 출판사",
                null,
                "BACKEND",
                "테스트 교재",
                32000,
                10,
                null,
                Book.Status.ON_SALE
        );

        ReflectionTestUtils.setField(book, "id", 21L);
    }

    private Order createOrder(
            Long orderId,
            int quantity,
            LocalDateTime createdAt
    ) {
        Order order = Order.create(member);

        ReflectionTestUtils.setField(
                order, "id", orderId
        );

        ReflectionTestUtils.setField(
                order, "createdAt", createdAt
        );

        order.addItem(book, quantity);

        return order;
    }

    // 01. 정상 페이징 메타데이터
    @Test
    @DisplayName("주문 목록과 페이징 메타데이터가 매핑된다")
    void mapsPageMetadata() {
        Order order = createOrder(
                1L, 2, CREATED_AT
        );

        Page<Order> orders = new PageImpl<>(
                List.of(order),
                PageRequest.of(2, 10),
                21
        );

        OrderPageResponse response =
                OrderPageResponse.from(orders);

        assertThat(response.page()).isEqualTo(2);
        assertThat(response.size()).isEqualTo(10);
        assertThat(response.totalElements()).isEqualTo(21L);
        assertThat(response.totalPages()).isEqualTo(3);
        assertThat(response.content()).hasSize(1);

        OrderSummaryResponse summary =
                response.content().get(0);

        assertThat(summary.orderId()).isEqualTo(1L);
        assertThat(summary.status())
                .isEqualTo("PENDING_PAYMENT");
        assertThat(summary.totalPrice()).isEqualTo(64000);
        assertThat(summary.createdAt()).isEqualTo(CREATED_AT);
    }

    // 02. 빈 주문 목록
    @Test
    @DisplayName("주문 내역이 없으면 빈 목록과 0건을 반환한다")
    void mapsEmptyPage() {
        Page<Order> orders = Page.empty(
                PageRequest.of(0, 10)
        );

        OrderPageResponse response =
                OrderPageResponse.from(orders);

        assertThat(response.content()).isEmpty();
        assertThat(response.page()).isZero();
        assertThat(response.size()).isEqualTo(10);
        assertThat(response.totalElements()).isZero();
        assertThat(response.totalPages()).isZero();
    }

    // 03. 조회 범위를 벗어난 페이지
    @Test
    @DisplayName("범위 밖 페이지는 빈 목록과 기존 전체 건수를 반환한다")
    void mapsOutOfRangePage() {
        Page<Order> orders = new PageImpl<>(
                List.of(),
                PageRequest.of(5, 10),
                21
        );

        OrderPageResponse response =
                OrderPageResponse.from(orders);

        assertThat(response.content()).isEmpty();
        assertThat(response.page()).isEqualTo(5);
        assertThat(response.size()).isEqualTo(10);
        assertThat(response.totalElements()).isEqualTo(21L);
        assertThat(response.totalPages()).isEqualTo(3);
    }

    // 04. 복수 주문 및 기존 정렬 순서 유지
    @Test
    @DisplayName("여러 주문을 DTO로 변환하면서 기존 순서를 유지한다")
    void preservesOrderSequence() {
        Order latestOrder = createOrder(
                3L, 3, CREATED_AT.plusDays(1)
        );

        Order secondOrder = createOrder(
                2L, 2, CREATED_AT
        );

        Order oldestOrder = createOrder(
                1L, 1, CREATED_AT.minusDays(1)
        );

        latestOrder.markPaid();
        oldestOrder.markCancelled();

        Page<Order> orders = new PageImpl<>(
                List.of(
                        latestOrder,
                        secondOrder,
                        oldestOrder
                ),
                PageRequest.of(0, 10),
                3
        );

        OrderPageResponse response =
                OrderPageResponse.from(orders);

        assertThat(response.content())
                .extracting(OrderSummaryResponse::orderId)
                .containsExactly(3L, 2L, 1L);

        assertThat(response.content())
                .extracting(OrderSummaryResponse::status)
                .containsExactly(
                        "PAID",
                        "PENDING_PAYMENT",
                        "CANCELLED"
                );

        assertThat(response.content())
                .extracting(OrderSummaryResponse::totalPrice)
                .containsExactly(96000, 64000, 32000);

        assertThat(response.page()).isZero();
        assertThat(response.size()).isEqualTo(10);
        assertThat(response.totalElements()).isEqualTo(3L);
        assertThat(response.totalPages()).isEqualTo(1);
    }
}