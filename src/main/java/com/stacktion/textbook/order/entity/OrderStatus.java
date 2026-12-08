package com.stacktion.textbook.order.entity;

/**
 * 주문 상태
 * - PENDING_PAYMENT: 결제대기 (주문 생성 직후)
 * - PAID: 결제완료
 * - CANCELLED: 주문취소
 */
public enum OrderStatus {
    PENDING_PAYMENT,
    PAID,
    CANCELLED
}