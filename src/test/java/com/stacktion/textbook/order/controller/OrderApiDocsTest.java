package com.stacktion.textbook.order.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 주문 생성 API 의 Swagger 문서 확인
 * - OrderApi 인터페이스로 옮긴 설명이 실제 Swagger 문서(/v3/api-docs)에 나오는지 검사해요.
 */
@SpringBootTest
@AutoConfigureMockMvc
class OrderApiDocsTest {

    private static final String CREATE = "$.paths['/api/orders'].post";

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("주문 생성: 201, 400, 401, 404, 409 응답이 모두 문서에 나온다")
    void createOrder_allResponsesDocumented() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(CREATE + ".summary").value("주문 생성"))
                .andExpect(jsonPath(CREATE + ".responses['201']").value(notNullValue()))
                .andExpect(jsonPath(CREATE + ".responses['400']").value(notNullValue()))
                .andExpect(jsonPath(CREATE + ".responses['401']").value(notNullValue()))   // @LoginRequiredErrors
                .andExpect(jsonPath(CREATE + ".responses['404']").value(notNullValue()))
                .andExpect(jsonPath(CREATE + ".responses['409']").value(notNullValue()));
    }

    @Test
    @DisplayName("주문 생성 409: 재고 부족, 판매 중 아님, 동시 주문 충돌 예시 3개가 나온다")
    void createOrder_conflictExamples() throws Exception {
        String examples = CREATE + ".responses['409'].content['application/json'].examples";

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(examples + "['재고 부족']").exists())
                .andExpect(jsonPath(examples + "['판매 중이 아닌 교재']").exists())
                .andExpect(jsonPath(examples + "['동시 주문 충돌 (락 대기 3초 초과)']").exists())
                .andExpect(content().string(containsString("CONCURRENT_UPDATE")));
    }

    @Test
    @DisplayName("주문 생성 400: 교재당 10권 초과 예시가 나온다")
    void createOrder_quantityExceededExample() throws Exception {
        String examples = CREATE + ".responses['400'].content['application/json'].examples";

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(examples + "['교재당 10권 초과']").exists())
                .andExpect(content().string(containsString("CART_QUANTITY_EXCEEDED")));
    }
}
