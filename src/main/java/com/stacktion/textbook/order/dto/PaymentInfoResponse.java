package com.stacktion.textbook.order.dto;

import com.stacktion.textbook.order.entity.Order;
import java.time.LocalDateTime;

/**
 * 주문 한 건의 결제 기록 (주문 내역 화면에 결제·환불 금액과 배송 상태를 보여주는 용도)
 * - paidAmount   : 결제한 금액 (결제 전이면 0)
 * - refundAmount : 결제 후 취소해서 돌려받은 금액 (없으면 0)
 * - deliveryStatus : READY(배송 대기) / SHIPPING(배송 중) / DELIVERED(배송 완료), 결제 전이면 null
 * - cancelReason : 취소 사유 (취소하지 않았거나 사유가 없으면 null, 자동 취소면 "결제 시간 초과로 자동 취소")
 */
public record PaymentInfoResponse(
        Long orderId,
        String status,
        String deliveryStatus,
        int paidAmount,
        int refundAmount,
        LocalDateTime paidAt,
        String cancelReason
) {

    public static PaymentInfoResponse from(Order order) {
        String delivery = (order.getDeliveryStatus() == null) ? null : order.getDeliveryStatus().name();
        return new PaymentInfoResponse(
                order.getId(),
                order.getStatus().name(),
                delivery,
                order.getPaidAmount(),
                order.getRefundAmount(),
                order.getPaidAt(),
                order.getCancelReason());
    }
}
