package com.stacktion.textbook.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.member.repository.MemberRepository;
import io.jsonwebtoken.Jwts;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Date;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * JWT 위조·만료 테스트: 토큰을 고치거나, 다른 키로 만들거나, 기한이 지나면 모두 401 로 막히는지 확인해요.
 *
 * JWT = 헤더.내용.서명
 *  - 내용은 누구나 읽고 바꿀 수 있지만, 서명은 서버의 비밀키가 있어야 만들 수 있어요.
 *  - 그래서 내용을 바꾸면 서명과 맞지 않아 서버가 위조를 알아채요.
 */
@SpringBootTest
@AutoConfigureMockMvc
class JwtForgeryTest {

    private static final String MY_INFO_URL = "/api/members/me";
    // 없는 주문 번호: 관리자 검사를 통과하면 404, 막히면 401·403 이 나와요
    private static final String ADMIN_URL = "/api/admin/orders/999999999/delivery/start";
    private static final String EMAIL = "jwt-forgery@test.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private MemberRepository memberRepository;

    @Value("${jwt.secret}")
    private String secret;

    private Long memberId;
    private String userToken;

    @BeforeEach
    void setUp() {
        memberId = memberRepository.save(Member.builder()
                .email(EMAIL)
                .password("pw")
                .name("위조테스트")
                .build()).getId();
        userToken = jwtTokenProvider.createToken(memberId, EMAIL, "USER");
    }

    @AfterEach
    void cleanUp() {
        memberRepository.deleteById(memberId);
    }

    @Test
    @DisplayName("(기준) 진짜 토큰은 통과한다: 회원은 내 정보 200, 관리자는 관리자 API 검사를 통과해 404(없는 주문)")
    void realToken_passes() throws Exception {
        mockMvc.perform(get(MY_INFO_URL).header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk());

        String adminToken = jwtTokenProvider.createToken(memberId, EMAIL, "ADMIN");
        mockMvc.perform(post(ADMIN_URL).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.data.code").value("ORDER_NOT_FOUND"));
    }

    @Test
    @DisplayName("권한을 USER → ADMIN 으로 바꾼 토큰은 401")
    void changedRole_401() throws Exception {
        expectUnauthorized(changePayload("\"role\":\"USER\"", "\"role\":\"ADMIN\""));
    }

    @Test
    @DisplayName("회원 번호를 다른 사람으로 바꾼 토큰은 401")
    void changedMemberId_401() throws Exception {
        expectUnauthorized(changePayload("\"sub\":\"" + memberId + "\"", "\"sub\":\"" + (memberId + 1) + "\""));
    }

    @Test
    @DisplayName("다른 비밀키로 서명한 토큰은 401")
    void signedWithOtherKey_401() throws Exception {
        String token = Jwts.builder()
                .subject(String.valueOf(memberId))
                .claim("email", EMAIL)
                .claim("role", "ADMIN")
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Jwts.SIG.HS256.key().build())   // 공격자가 만든 키
                .compact();

        expectUnauthorized(token);
    }

    @Test
    @DisplayName("서명을 지운 토큰은 401")
    void removedSignature_401() throws Exception {
        expectUnauthorized(userToken.substring(0, userToken.lastIndexOf('.') + 1));
    }

    @Test
    @DisplayName("서명 방식을 none 으로 속인 토큰은 401")
    void algNone_401() throws Exception {
        String payload = "{\"sub\":\"" + memberId + "\",\"email\":\"" + EMAIL + "\",\"role\":\"ADMIN\"}";

        expectUnauthorized(encode("{\"alg\":\"none\"}") + "." + encode(payload) + ".");
    }

    @Test
    @DisplayName("기한이 지난 토큰은 401")
    void expiredToken_401() throws Exception {
        // 진짜 비밀키로 만들었지만 1분 전에 끝난 토큰
        String token = new JwtTokenProvider(secret, -60_000).createToken(memberId, EMAIL, "ADMIN");

        expectUnauthorized(token);
    }

    /** 회원 API 와 관리자 API 모두 401 로 막히는지 확인 */
    private void expectUnauthorized(String token) throws Exception {
        mockMvc.perform(get(MY_INFO_URL).header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.data.code").value("UNAUTHORIZED"));
        mockMvc.perform(post(ADMIN_URL).header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.data.code").value("UNAUTHORIZED"));
    }

    /** 토큰의 내용만 바꾸고 서명은 그대로 둔 위조 토큰 만들기 */
    private String changePayload(String before, String after) {
        String[] parts = userToken.split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        assertThat(payload).as("바꿀 내용이 토큰 안에 있는지").contains(before);
        return parts[0] + "." + encode(payload.replace(before, after)) + "." + parts[2];
    }

    private String encode(String text) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }
}
