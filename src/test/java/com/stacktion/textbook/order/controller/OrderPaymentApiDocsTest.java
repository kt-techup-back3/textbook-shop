package com.stacktion.textbook.order.controller;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 결제·취소 API 의 Swagger 문서 확인
 * - OrderPaymentApi 인터페이스의 설명이 실제 Swagger 문서(/v3/api-docs)에 나오는지 검사해요.
 */
@SpringBootTest
@AutoConfigureMockMvc
class OrderPaymentApiDocsTest {

    @Autowired
    private MockMvc mockMvc;

    @ParameterizedTest(name = "{0} {1} → {2}")
    @CsvSource(delimiter = '|', textBlock = """
            post | /api/orders/{orderId}/payment | 200 400 401 402 403 404 409
            post | /api/orders/{orderId}/cancel | 200 400 401 403 404 409
            get | /api/orders/{orderId}/payment | 200 400 401 403 404
            """)
    @DisplayName("API마다 성공·오류 응답 코드가 모두 문서에 나온다")
    void allResponsesDocumented(String method, String path, String codes) throws Exception {
        for (String code : codes.split(" ")) {
            mockMvc.perform(get("/v3/api-docs"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath(operation(method, path) + ".responses['" + code + "']").value(notNullValue()));
        }
    }

    @ParameterizedTest(name = "{0} {1} {2} [{3}] → {4}")
    @CsvSource(delimiter = '|', textBlock = """
            post | /api/orders/{orderId}/payment | 400 | 0원·음수 | INVALID_INPUT
            post | /api/orders/{orderId}/payment | 402 | 금액 불일치 | PAYMENT_AMOUNT_MISMATCH
            post | /api/orders/{orderId}/payment | 409 | 처리할 수 없는 주문 상태 | INVALID_ORDER_STATUS
            post | /api/orders/{orderId}/payment | 409 | 동시 요청 충돌 | CONCURRENT_UPDATE
            post | /api/orders/{orderId}/cancel | 404 | 없는 교재 | BOOK_NOT_FOUND
            post | /api/orders/{orderId}/cancel | 409 | 처리할 수 없는 주문 상태 | INVALID_ORDER_STATUS
            get | /api/orders/{orderId}/payment | 403 | 남의 주문 | FORBIDDEN
            post | /api/admin/orders/{orderId}/delivery/start | 409 | 동시 요청 충돌 | CONCURRENT_UPDATE
            post | /api/admin/orders/{orderId}/delivery/start | 400 | 값 형식 오류 | INVALID_INPUT
            post | /api/admin/orders/{orderId}/delivery/complete | 409 | 동시 요청 충돌 | CONCURRENT_UPDATE
            post | /api/admin/orders/{orderId}/delivery/complete | 400 | 값 형식 오류 | INVALID_INPUT
            get | /api/orders/{orderId}/payment | 404 | 없는 주문 | ORDER_NOT_FOUND
            """)
    @DisplayName("오류 예시의 에러 코드가 맞다")
    void errorExamples(String method, String path, String status, String name, String code) throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(operation(method, path) + ".responses['" + status
                        + "'].content['application/json'].examples['" + name + "'].value.data.code").value(code));
    }

    private String operation(String method, String path) {
        return "$.paths['" + path + "']." + method;
    }
}
