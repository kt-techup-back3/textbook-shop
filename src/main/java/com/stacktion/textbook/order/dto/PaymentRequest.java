package com.stacktion.textbook.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * 모의 결제 요청
 * 요청 예) { "amount": 45000 }
 *
 * 모의 결제 규칙 (진짜 결제사 대신 우리가 정한 규칙)
 *   - 보낸 금액(amount)이 주문 총 금액과 같으면 → 결제 성공
 *   - 다르면                                     → 결제 실패 (402 PAYMENT_AMOUNT_MISMATCH)
 *   - 0원·음수                                   → 요청 오류 (400 INVALID_INPUT)
 */
public record PaymentRequest(

        @Schema(description = "결제 금액 (주문 총 금액과 같아야 성공)", example = "28000")
        @NotNull(message = "결제 금액은 필수입니다.")
        @Positive(message = "결제 금액은 0보다 커야 합니다.")
        Integer amount
) {
}
