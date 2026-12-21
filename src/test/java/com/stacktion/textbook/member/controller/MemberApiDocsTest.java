package com.stacktion.textbook.member.controller;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 회원 API 의 Swagger 문서 확인
 * - MemberApi 인터페이스로 옮긴 설명이 실제 Swagger 문서(/v3/api-docs)에 나오는지 검사해요.
 * - 예시는 이름으로 찾아서, 그 예시 안의 data.code 값을 직접 비교해요.
 * - 예시가 하나뿐이고 이름이 없으면 Swagger 문서에는 examples 대신 example 로 들어가요.
 */
@SpringBootTest
@AutoConfigureMockMvc
class MemberApiDocsTest {

    private static final String SIGNUP = "$.paths['/api/members/signup'].post";
    private static final String LOGIN = "$.paths['/api/members/login'].post";
    private static final String ME = "$.paths['/api/members/me'].get";

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("회원가입: 400 예시와 409 DUPLICATE_EMAIL 이 나온다")
    void signup_documented() throws Exception {
        String badRequest = SIGNUP + ".responses['400'].content['application/json'].examples";

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(SIGNUP + ".responses['201']").value(notNullValue()))
                .andExpect(jsonPath(badRequest + "['이메일 형식 오류'].value.data.code").value("INVALID_INPUT"))
                .andExpect(jsonPath(badRequest + "['JSON 형식 오류'].value.data.code").value("INVALID_INPUT"))
                .andExpect(jsonPath(SIGNUP + ".responses['409'].content['application/json'].example.data.code")
                        .value("DUPLICATE_EMAIL"));
    }

    @Test
    @DisplayName("로그인: 401 LOGIN_FAILED 가 나온다")
    void login_documented() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(LOGIN + ".responses['200']").value(notNullValue()))
                .andExpect(jsonPath(LOGIN + ".responses['401'].content['application/json'].example.data.code")
                        .value("LOGIN_FAILED"));
    }

    @Test
    @DisplayName("내 정보 조회: 401(@LoginRequiredErrors)과 404 MEMBER_NOT_FOUND 가 나온다")
    void me_documented() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(ME + ".responses['200']").value(notNullValue()))
                .andExpect(jsonPath(ME + ".responses['401']").value(notNullValue()))
                .andExpect(jsonPath(ME + ".responses['404'].content['application/json'].example.data.code")
                        .value("MEMBER_NOT_FOUND"));
    }
}
