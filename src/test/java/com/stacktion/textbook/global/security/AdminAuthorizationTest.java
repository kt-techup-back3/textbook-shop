package com.stacktion.textbook.global.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 권한 테스트: /api/admin/** 는 ADMIN만 들어갈 수 있는지 확인합니다.
 * 아직 진짜 관리자 API가 없어서, 테스트에서만 쓰는 가짜 관리자 API를 만들어 확인해요.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(AdminAuthorizationTest.TestAdminController.class)
class AdminAuthorizationTest {

    private static final String ADMIN_URL = "/api/admin/test-ping";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    /** 테스트 전용 가짜 관리자 API (실제 서버에는 안 들어가요) */
    @RestController
    static class TestAdminController {
        @GetMapping(ADMIN_URL)
        String ping() {
            return "ok";
        }
    }

    @Test
    @DisplayName("토큰 없이 관리자 API를 부르면 401")
    void noToken_401() throws Exception {
        mockMvc.perform(get(ADMIN_URL))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.data.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("일반 회원(USER)이 관리자 API를 부르면 403")
    void userToken_403() throws Exception {
        String userToken = jwtTokenProvider.createToken(1L, "user@test.com", "USER");

        mockMvc.perform(get(ADMIN_URL)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.data.code").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("관리자(ADMIN)가 관리자 API를 부르면 200")
    void adminToken_200() throws Exception {
        String adminToken = jwtTokenProvider.createToken(2L, "admin@stacktion.com", "ADMIN");

        mockMvc.perform(get(ADMIN_URL)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }
}