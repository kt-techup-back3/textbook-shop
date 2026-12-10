package com.stacktion.textbook.cart.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class CourseBookCartResponse {
    // 장바구니에 담은 교재
    private List<Long> addedBookIds;

    // 품절이라 제외한 교재
    private List<Long> soldOutBookIds;

    // 이미 담겨있어서 제외한 교재
    private List<Long> alreadyInCartBookIds;

    // 응답 메시지
    public String createMessage() {
        String excludedMessage = createExcludedMessage();

        if (addedBookIds.isEmpty()) {
            // 제외된 교재도 없다면 강좌에 교재 자체가 없는 경우
            if (excludedMessage.isEmpty()) {
                return "이 강좌에 등록된 교재가 없습니다.";
            }
            return "담을 수 있는 교재가 없습니다." + excludedMessage;
        }

        return addedBookIds.size() + "권의 교재를 장바구니에 담았습니다." + excludedMessage;
    }

    // 제외 이유 메시지 (없으면 빈 문자열)
    private String createExcludedMessage() {
        if (soldOutBookIds.isEmpty() && alreadyInCartBookIds.isEmpty()) {
            return "";
        }
        return " (품절 " + soldOutBookIds.size() + "권, 이미 담긴 교재 " + alreadyInCartBookIds.size() + "권 제외)";
    }
}
