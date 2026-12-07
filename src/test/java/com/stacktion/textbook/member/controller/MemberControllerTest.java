package com.stacktion.textbook.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * 회원 API 입력값 검증 · 인증 테스트
 * - 실제 서버처럼 요청을 보내서 응답 상태코드와 공통 응답 형식을 확인합니다.
 * - DB는 테스트용 H2를 쓰고, 테스트가 끝나면 데이터는 되돌립니다(@Transactional).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MemberControllerTest {

    @Autowired
    private MockMvc mockMvc;

    private String signupJson(String email, String password, String name) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\",\"name\":\"" + name + "\"}";
    }

    private String loginJson(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }

    // ===== 회원가입 입력값 검증 =====

    @Test
    @DisplayName("회원가입 성공: 올바른 입력이면 201과 회원 정보를 돌려준다")
    void signup_success() throws Exception {
        mockMvc.perform(post("/api/members/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signupJson("valid@stacktion.com", "password123", "홍길동")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value("valid@stacktion.com"))
                .andExpect(jsonPath("$.data.role").value("USER"));
    }

    @Test
    @DisplayName("회원가입 실패: 이메일 형식이 틀리면 400 INVALID_INPUT")
    void signup_invalidEmail() throws Exception {
        mockMvc.perform(post("/api/members/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signupJson("not-an-email", "password123", "홍길동")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data.code").value("INVALID_INPUT"));
    }

    @Test
    @DisplayName("회원가입 실패: 비밀번호가 8자 미만이면 400 INVALID_INPUT")
    void signup_shortPassword() throws Exception {
        mockMvc.perform(post("/api/members/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signupJson("valid@stacktion.com", "1234", "홍길동")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.code").value("INVALID_INPUT"));
    }

    @Test
    @DisplayName("회원가입 실패: 이름이 비어 있으면 400 INVALID_INPUT")
    void signup_blankName() throws Exception {
        mockMvc.perform(post("/api/members/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signupJson("valid@stacktion.com", "password123", "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.code").value("INVALID_INPUT"));
    }

    @Test
    @DisplayName("회원가입 실패: 같은 이메일로 두 번 가입하면 409 DUPLICATE_EMAIL")
    void signup_duplicateEmail() throws Exception {
        String body = signupJson("dup@stacktion.com", "password123", "홍길동");
        mockMvc.perform(post("/api/members/signup").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/members/signup").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.data.code").value("DUPLICATE_EMAIL"));
    }

    // ===== 로그인 입력값 검증 =====

    @Test
    @DisplayName("로그인 실패: 비밀번호가 비어 있으면 400 INVALID_INPUT")
    void login_blankPassword() throws Exception {
        mockMvc.perform(post("/api/members/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("valid@stacktion.com", "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.code").value("INVALID_INPUT"));
    }

    // ===== 인증 (JWT) =====

    @Test
    @DisplayName("내 정보 조회 실패: 토큰 없이 요청하면 401 UNAUTHORIZED")
    void me_withoutToken() throws Exception {
        mockMvc.perform(get("/api/members/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("내 정보 조회 실패: 잘못된 토큰이면 401 UNAUTHORIZED")
    void me_invalidToken() throws Exception {
        mockMvc.perform(get("/api/members/me").header("Authorization", "Bearer wrong.token.value"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.data.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("전체 흐름: 회원가입 → 로그인 → 받은 토큰으로 내 정보 조회 200")
    void signup_login_me_flow() throws Exception {
        // 1. 회원가입
        mockMvc.perform(post("/api/members/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signupJson("flow@stacktion.com", "password123", "흐름테스트")))
                .andExpect(status().isCreated());

        // 2. 로그인 → 응답에서 토큰 꺼내기
        String loginBody = mockMvc.perform(post("/api/members/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("flow@stacktion.com", "password123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andReturn().getResponse().getContentAsString();

        Matcher matcher = Pattern.compile("\"accessToken\"\\s*:\\s*\"([^\"]+)\"").matcher(loginBody);
        assertThat(matcher.find()).isTrue();
        String token = matcher.group(1);

        // 3. 토큰으로 내 정보 조회
        mockMvc.perform(get("/api/members/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("flow@stacktion.com"))
                .andExpect(jsonPath("$.data.name").value("흐름테스트"));
    }
}
