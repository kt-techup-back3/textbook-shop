package com.stacktion.textbook.order.entity;

/**
 * 배송 상태 (결제가 끝난 주문만 가짐, 결제 전·결제 없이 취소된 주문은 null)
 * - READY: 배송 대기 (결제 직후)
 * - SHIPPING: 배송 중 (이때부터 주문 취소 불가)
 * - DELIVERED: 배송 완료
 */
public enum DeliveryStatus {
    READY,
    SHIPPING,
    DELIVERED
}
