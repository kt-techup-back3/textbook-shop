package com.stacktion.textbook.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/**
 * 주문 취소 요청 (body 는 생략해도 돼요)
 * 요청 예) { "reason": "단순 변심" }
 *         { "reason": "기타: 다른 교재로 바꿀게요" }
 */
public record OrderCancelRequest(

        @Schema(description = "취소 사유 (200자 이하, 생략 가능)", example = "단순 변심")
        @Size(max = 200, message = "취소 사유는 200자 이하여야 합니다.")
        String reason
) {
}
