package com.stacktion.textbook.cart.controller;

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
 * 장바구니 API 의 Swagger 문서 확인
 * - CartApi 인터페이스의 설명이 실제 Swagger 문서(/v3/api-docs)에 나오는지 검사해요.
 */
@SpringBootTest
@AutoConfigureMockMvc
class CartApiDocsTest {

    @Autowired
    private MockMvc mockMvc;

    @ParameterizedTest(name = "{0} {1} → {2}")
    @CsvSource(delimiter = '|', textBlock = """
            post | /api/cart-items | 200 400 401 404 409
            get | /api/cart-items | 200 401
            get | /api/cart-items/summary | 200 400 401 403 404
            patch | /api/cart-items/{cartItemId} | 200 400 401 403 404 409
            delete | /api/cart-items/{cartItemId} | 200 400 401 403 404
            delete | /api/cart-items | 200 400 401 403 404
            delete | /api/cart-items/unavailable | 200 401
            post | /api/cart-items/checkout | 200 400 401 403 404 409
            delete | /api/cart-items/payment-complete | 200 400 401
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
            post | /api/cart-items | 400 | 한 번에 10권 초과 | INVALID_INPUT
            post | /api/cart-items | 400 | 담긴 수량과 합쳐 10권 초과 | CART_QUANTITY_EXCEEDED
            post | /api/cart-items | 404 | 없는 교재 | BOOK_NOT_FOUND
            post | /api/cart-items | 409 | 재고 부족 | OUT_OF_STOCK
            post | /api/cart-items | 409 | 동시 담기 충돌 | CONCURRENT_UPDATE
            patch | /api/cart-items/{cartItemId} | 400 | 한 번에 10권 초과 | INVALID_INPUT
            patch | /api/cart-items/{cartItemId} | 403 | 남의 항목 | FORBIDDEN
            delete | /api/cart-items/{cartItemId} | 404 | 없는 항목 | CART_ITEM_NOT_FOUND
            post | /api/cart-items/checkout | 409 | 판매 중이 아닌 교재 | BOOK_NOT_ON_SALE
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
