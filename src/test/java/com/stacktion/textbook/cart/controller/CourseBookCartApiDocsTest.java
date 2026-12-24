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
 * 교재 세트 장바구니 담기 API 의 Swagger 문서 확인
 * - CourseBookCartApi 인터페이스의 설명이 실제 Swagger 문서(/v3/api-docs)에 나오는지 검사해요.
 */
@SpringBootTest
@AutoConfigureMockMvc
class CourseBookCartApiDocsTest {

    @Autowired
    private MockMvc mockMvc;

    @ParameterizedTest(name = "{0} {1} → {2}")
    @CsvSource(delimiter = '|', textBlock = """
            post | /api/cart-items/courses/{courseId} | 200 400 401 404 409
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
            post | /api/cart-items/courses/{courseId} | 400 | 잘못된 과정 ID 타입 | INVALID_INPUT
            post | /api/cart-items/courses/{courseId} | 404 | 없는 과정 | COURSE_NOT_FOUND
            post | /api/cart-items/courses/{courseId} | 404 | 없는 회원 | MEMBER_NOT_FOUND
            post | /api/cart-items/courses/{courseId} | 409 | 동시 담기 충돌 | CONCURRENT_UPDATE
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
