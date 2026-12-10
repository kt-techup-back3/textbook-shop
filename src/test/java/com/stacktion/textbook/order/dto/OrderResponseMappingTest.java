package com.stacktion.textbook.order.dto;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.order.entity.Order;
import com.stacktion.textbook.order.entity.OrderStatus;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class OrderResponseMappingTest {

    private static final LocalDateTime CREATED_AT =
            LocalDateTime.of(2026, 12, 10, 10, 30);

    private Order order;
    private Book book;

    @BeforeEach
    void setUp() {
        Member member = Member.builder()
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

        order = Order.create(member);

        ReflectionTestUtils.setField(order, "id", 1L);
        ReflectionTestUtils.setField(
                order, "createdAt", CREATED_AT
        );

        order.addItem(book, 2);
    }

    // 01. 주문 요약 DTO 매핑
    @Test
    @DisplayName("주문 요약 응답에 주문 기본 정보가 매핑된다")
    void mapsOrderSummary() {
        OrderSummaryResponse response =
                OrderSummaryResponse.from(order);

        assertThat(response.orderId()).isEqualTo(1L);
        assertThat(response.status())
                .isEqualTo("PENDING_PAYMENT");
        assertThat(response.totalPrice()).isEqualTo(64000);
        assertThat(response.createdAt()).isEqualTo(CREATED_AT);
    }

    // 02. 주문 상세 DTO 매핑
    @Test
    @DisplayName("주문 상세 응답에 주문 및 상품 정보가 매핑된다")
    void mapsOrderDetail() {
        OrderDetailResponse response =
                OrderDetailResponse.from(order);

        assertThat(response.orderId()).isEqualTo(1L);
        assertThat(response.status())
                .isEqualTo("PENDING_PAYMENT");
        assertThat(response.totalPrice()).isEqualTo(64000);
        assertThat(response.createdAt()).isEqualTo(CREATED_AT);
        assertThat(response.items()).hasSize(1);

        OrderDetailResponse.Item item =
                response.items().get(0);

        assertThat(item.bookId()).isEqualTo(21L);
        assertThat(item.title())
                .isEqualTo("Spring Boot 실전 입문");
        assertThat(item.quantity()).isEqualTo(2);
        assertThat(item.orderPrice()).isEqualTo(32000);
    }

    // 03. 모든 주문 상태 매핑
    @ParameterizedTest
    @EnumSource(OrderStatus.class)
    @DisplayName("모든 주문 상태가 문자열로 매핑된다")
    void mapsAllOrderStatuses(OrderStatus status) {
        switch (status) {
            case PENDING_PAYMENT -> {
                // 주문 생성 시 기본 상태
            }
            case PAID -> order.markPaid();
            case CANCELLED -> order.markCancelled();
        }

        OrderSummaryResponse summary =
                OrderSummaryResponse.from(order);

        OrderDetailResponse detail =
                OrderDetailResponse.from(order);

        assertThat(summary.status()).isEqualTo(status.name());
        assertThat(detail.status()).isEqualTo(status.name());
    }

    // 04. 주문 당시 가격 유지
    @Test
    @DisplayName("교재 가격이 변경되어도 주문 당시 가격을 반환한다")
    void preservesOrderPriceSnapshot() {
        book.updateDetails(
                "Spring Boot 실전 입문",
                "테스트 저자",
                "테스트 출판사",
                null,
                "BACKEND",
                "테스트 교재",
                40000,
                null
        );

        OrderDetailResponse response =
                OrderDetailResponse.from(order);

        assertThat(book.getPrice()).isEqualTo(40000);
        assertThat(response.totalPrice()).isEqualTo(64000);
        assertThat(response.items().get(0).orderPrice())
                .isEqualTo(32000);

        assertThat(OrderSummaryResponse.from(order).totalPrice())
                .isEqualTo(64000);
    }

    // 05. 현재 교재명 반환
    @Test
    @DisplayName("교재명이 변경되면 현재 교재명을 반환한다")
    void mapsCurrentBookTitle() {
        book.updateDetails(
                "Spring Boot 실전 입문 개정판",
                "테스트 저자",
                "테스트 출판사",
                null,
                "BACKEND",
                "테스트 교재",
                32000,
                null
        );

        OrderDetailResponse response =
                OrderDetailResponse.from(order);

        assertThat(response.items().get(0).title())
                .isEqualTo("Spring Boot 실전 입문 개정판");
    }

    // 06. 판매 중지 교재 조회
    @Test
    @DisplayName("판매 중지된 교재도 기존 주문 상세에 포함된다")
    void includesInactiveBook() {
        book.deactivate();

        OrderDetailResponse response =
                OrderDetailResponse.from(order);

        assertThat(book.getStatus())
                .isEqualTo(Book.Status.INACTIVE);

        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).bookId())
                .isEqualTo(21L);
        assertThat(response.items().get(0).orderPrice())
                .isEqualTo(32000);
    }

    // 07. 복수 주문 상품 매핑
    @Test
    @DisplayName("여러 교재의 주문 상품과 총 금액이 매핑된다")
    void mapsMultipleOrderItems() {
        Book secondBook = new Book(
                "Java 프로그래밍 입문",
                "테스트 저자",
                "테스트 출판사",
                null,
                "BACKEND",
                "Java 기초 교재",
                28000,
                10,
                null,
                Book.Status.ON_SALE
        );

        ReflectionTestUtils.setField(secondBook, "id", 22L);

        order.addItem(secondBook, 3);

        OrderDetailResponse response =
                OrderDetailResponse.from(order);

        assertThat(response.totalPrice()).isEqualTo(148000);
        assertThat(response.items()).hasSize(2);

        assertThat(response.items())
                .extracting(OrderDetailResponse.Item::bookId)
                .containsExactlyInAnyOrder(21L, 22L);

        assertThat(response.items())
                .filteredOn(item -> item.bookId().equals(22L))
                .singleElement()
                .satisfies(item -> {
                    assertThat(item.title())
                            .isEqualTo("Java 프로그래밍 입문");
                    assertThat(item.quantity()).isEqualTo(3);
                    assertThat(item.orderPrice()).isEqualTo(28000);
                });
    }
}