package com.stacktion.textbook.order.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.stacktion.textbook.book.entity.Book;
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

    // ===== 배송 상태 =====

    @Test
    @DisplayName("결제하면 배송 대기가 되고 결제 시각이 남는다")
    void markPaid_setsDeliveryReady() {
        assertThat(order.getDeliveryStatus()).isNull();

        order.markPaid();

        assertThat(order.getDeliveryStatus()).isEqualTo(DeliveryStatus.READY);
        assertThat(order.getPaidAt()).isNotNull();
    }

    @Test
    @DisplayName("배송 대기 → 배송 중 → 배송 완료")
    void delivery_flow() {
        order.markPaid();

        order.startShipping();
        assertThat(order.getDeliveryStatus()).isEqualTo(DeliveryStatus.SHIPPING);

        order.completeDelivery();
        assertThat(order.getDeliveryStatus()).isEqualTo(DeliveryStatus.DELIVERED);
    }

    @Test
    @DisplayName("결제 전 주문은 배송 시작 불가")
    void startShipping_notPaid() {
        CustomException e = assertThrows(CustomException.class, () -> order.startShipping());

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_ORDER_STATUS);
        assertThat(order.getDeliveryStatus()).isNull();
    }

    @Test
    @DisplayName("배송 중이 아니면 배송 완료 불가, 배송 시작도 두 번 불가")
    void delivery_invalidTransitions() {
        order.markPaid();

        CustomException complete = assertThrows(CustomException.class, () -> order.completeDelivery());
        assertThat(complete.getErrorCode()).isEqualTo(ErrorCode.INVALID_ORDER_STATUS);

        order.startShipping();
        CustomException twice = assertThrows(CustomException.class, () -> order.startShipping());
        assertThat(twice.getErrorCode()).isEqualTo(ErrorCode.INVALID_ORDER_STATUS);
        assertThat(order.getDeliveryStatus()).isEqualTo(DeliveryStatus.SHIPPING);
    }

    @Test
    @DisplayName("취소된 주문은 배송 시작 불가")
    void startShipping_cancelled() {
        order.markPaid();
        order.markCancelled();

        CustomException e = assertThrows(CustomException.class, () -> order.startShipping());

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_ORDER_STATUS);
    }

    @Test
    @DisplayName("배송 중이면 취소 불가, 상태는 PAID 그대로")
    void markCancelled_shipping() {
        order.markPaid();
        order.startShipping();

        CustomException e = assertThrows(CustomException.class, () -> order.markCancelled("단순 변심"));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_ORDER_STATUS);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(order.getCancelReason()).isNull();
    }

    @Test
    @DisplayName("배송 완료면 취소 불가")
    void markCancelled_delivered() {
        order.markPaid();
        order.startShipping();
        order.completeDelivery();

        CustomException e = assertThrows(CustomException.class, () -> order.markCancelled());

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_ORDER_STATUS);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
    }

    // ===== 결제·환불 금액 =====

    private void addBook(int price, int quantity) {
        Book book = new Book("자바의 정석", "저자", "출판사", "9780000000001", "IT", "설명",
                price, 100, null, Book.Status.ON_SALE);
        order.addItem(book, quantity);
    }

    @Test
    @DisplayName("결제 전: 결제 0원, 환불 0원")
    void amounts_beforePayment() {
        addBook(15000, 2);

        assertThat(order.getPaidAmount()).isZero();
        assertThat(order.getRefundAmount()).isZero();
    }

    @Test
    @DisplayName("결제 후: 결제 금액 = 총 금액, 환불 0원")
    void amounts_paid() {
        addBook(15000, 2);
        order.markPaid();

        assertThat(order.getPaidAmount()).isEqualTo(30000);
        assertThat(order.getRefundAmount()).isZero();
    }

    @Test
    @DisplayName("결제 후 취소: 결제 금액과 환불 금액 모두 총 금액")
    void amounts_paidThenCancelled() {
        addBook(15000, 2);
        order.markPaid();
        order.markCancelled();

        assertThat(order.getPaidAmount()).isEqualTo(30000);
        assertThat(order.getRefundAmount()).isEqualTo(30000);
    }

    @Test
    @DisplayName("결제 없이 취소: 결제·환불 모두 0원")
    void amounts_cancelledWithoutPayment() {
        addBook(15000, 2);
        order.markCancelled();

        assertThat(order.getPaidAmount()).isZero();
        assertThat(order.getRefundAmount()).isZero();
    }
}
