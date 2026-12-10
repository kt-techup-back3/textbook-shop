package com.stacktion.textbook.order.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.member.entity.Member;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Order 상태 변경 테스트 (DB 없이 엔티티만)
 * markPaid() / markCancelled() 가 스스로 잘못된 상태 변경을 막는지 확인한다.
 */
class OrderTest {

    private Order order;

    @BeforeEach
    void setUp() {
        Member member = Member.builder()
                .email("order@test.com")
                .password("pw")
                .name("주문자")
                .build();
        order = Order.create(member);   // 처음 상태: 결제대기
    }

    // ===== markPaid =====

    @Test
    @DisplayName("결제대기 주문은 결제하면 PAID")
    void markPaid_success() {
        order.markPaid();

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
    }

    @Test
    @DisplayName("이미 결제한 주문을 또 결제하면 INVALID_ORDER_STATUS, 상태는 PAID 그대로")
    void markPaid_alreadyPaid() {
        order.markPaid();

        CustomException e = assertThrows(CustomException.class, () -> order.markPaid());

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_ORDER_STATUS);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
    }

    @Test
    @DisplayName("취소된 주문을 결제하면 INVALID_ORDER_STATUS, 상태는 CANCELLED 그대로")
    void markPaid_cancelled() {
        order.markCancelled();

        CustomException e = assertThrows(CustomException.class, () -> order.markPaid());

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_ORDER_STATUS);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    // ===== markCancelled =====

    @Test
    @DisplayName("결제대기 주문은 취소하면 CANCELLED")
    void markCancelled_pending() {
        order.markCancelled();

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    @DisplayName("결제완료 주문도 취소하면 CANCELLED (모의 환불)")
    void markCancelled_paid() {
        order.markPaid();

        order.markCancelled();

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    @DisplayName("이미 취소한 주문을 또 취소하면 INVALID_ORDER_STATUS")
    void markCancelled_twice() {
        order.markCancelled();

        CustomException e = assertThrows(CustomException.class, () -> order.markCancelled());

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_ORDER_STATUS);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }
}
