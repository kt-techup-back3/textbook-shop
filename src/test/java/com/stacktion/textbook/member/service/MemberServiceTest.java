package com.stacktion.textbook.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.global.security.JwtTokenProvider;
import com.stacktion.textbook.member.dto.LoginRequest;
import com.stacktion.textbook.member.dto.LoginResponse;
import com.stacktion.textbook.member.dto.MemberResponse;
import com.stacktion.textbook.member.dto.SignupRequest;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.member.repository.MemberRepository;

@ExtendWith(MockitoExtension.class)
class MemberServiceTest {

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @InjectMocks
    private MemberService memberService;

    // ===== 테스트용 데이터 만들기 =====

    private SignupRequest signupRequest(String email, String password, String name) {
        SignupRequest request = new SignupRequest();
        ReflectionTestUtils.setField(request, "email", email);
        ReflectionTestUtils.setField(request, "password", password);
        ReflectionTestUtils.setField(request, "name", name);
        return request;
    }

    private LoginRequest loginRequest(String email, String password) {
        LoginRequest request = new LoginRequest();
        ReflectionTestUtils.setField(request, "email", email);
        ReflectionTestUtils.setField(request, "password", password);
        return request;
    }

    private Member savedMember() {
        Member member = Member.builder()
                .email("test@stacktion.com")
                .password("ENCODED_PASSWORD")
                .name("홍길동")
                .build();
        ReflectionTestUtils.setField(member, "id", 1L);
        return member;
    }

    // ===== 회원가입 =====

    @Test
    @DisplayName("회원가입 성공: 비밀번호는 암호화되어 저장되고, 권한은 USER로 저장된다")
    void signup_success() {
        // given
        SignupRequest request = signupRequest("test@stacktion.com", "password123", "홍길동");
        when(memberRepository.existsByEmail("test@stacktion.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("ENCODED_PASSWORD");
        when(memberRepository.save(any(Member.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // when
        MemberResponse response = memberService.signup(request);

        // then
        ArgumentCaptor<Member> captor = ArgumentCaptor.forClass(Member.class);
        verify(memberRepository).save(captor.capture());
        Member saved = captor.getValue();

        assertThat(saved.getPassword()).isEqualTo("ENCODED_PASSWORD");
        assertThat(saved.getPassword()).isNotEqualTo("password123");
        assertThat(saved.getRole()).isEqualTo("USER");
        assertThat(response.getEmail()).isEqualTo("test@stacktion.com");
        assertThat(response.getName()).isEqualTo("홍길동");
    }

    @Test
    @DisplayName("회원가입 실패: 이미 가입된 이메일이면 DUPLICATE_EMAIL(409) 예외, 저장하지 않는다")
    void signup_duplicateEmail() {
        // given
        SignupRequest request = signupRequest("test@stacktion.com", "password123", "홍길동");
        when(memberRepository.existsByEmail("test@stacktion.com")).thenReturn(true);

        // when & then
        assertThatThrownBy(() -> memberService.signup(request))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.DUPLICATE_EMAIL);

        verify(memberRepository, never()).save(any(Member.class));
    }

    // ===== 로그인 =====

    @Test
    @DisplayName("로그인 성공: 이메일과 비밀번호가 맞으면 Bearer 토큰을 발급한다")
    void login_success() {
        // given
        Member member = savedMember();
        when(memberRepository.findByEmail("test@stacktion.com")).thenReturn(Optional.of(member));
        when(passwordEncoder.matches("password123", "ENCODED_PASSWORD")).thenReturn(true);
        when(jwtTokenProvider.createToken(1L, "test@stacktion.com", "USER")).thenReturn("JWT_TOKEN");

        // when
        LoginResponse response = memberService.login(loginRequest("test@stacktion.com", "password123"));

        // then
        assertThat(response.accessToken()).isEqualTo("JWT_TOKEN");
        assertThat(response.tokenType()).isEqualTo("Bearer");
    }

    @Test
    @DisplayName("로그인 실패: 가입되지 않은 이메일이면 LOGIN_FAILED(401) 예외")
    void login_emailNotFound() {
        // given
        when(memberRepository.findByEmail("none@stacktion.com")).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> memberService.login(loginRequest("none@stacktion.com", "password123")))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.LOGIN_FAILED);
    }

    @Test
    @DisplayName("로그인 실패: 비밀번호가 틀리면 LOGIN_FAILED(401) 예외, 토큰을 만들지 않는다")
    void login_wrongPassword() {
        // given
        Member member = savedMember();
        when(memberRepository.findByEmail("test@stacktion.com")).thenReturn(Optional.of(member));
        when(passwordEncoder.matches("wrongpass", "ENCODED_PASSWORD")).thenReturn(false);

        // when & then
        assertThatThrownBy(() -> memberService.login(loginRequest("test@stacktion.com", "wrongpass")))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.LOGIN_FAILED);

        verify(jwtTokenProvider, never()).createToken(any(), any(), any());
    }

    // ===== 내 정보 조회 =====

    @Test
    @DisplayName("내 정보 조회 성공: 회원 정보를 돌려준다")
    void getMyInfo_success() {
        // given
        when(memberRepository.findById(1L)).thenReturn(Optional.of(savedMember()));

        // when
        MemberResponse response = memberService.getMyInfo(1L);

        // then
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getEmail()).isEqualTo("test@stacktion.com");
        assertThat(response.getRole()).isEqualTo("USER");
    }

    @Test
    @DisplayName("내 정보 조회 실패: 없는 회원이면 MEMBER_NOT_FOUND(404) 예외")
    void getMyInfo_notFound() {
        // given
        when(memberRepository.findById(99L)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> memberService.getMyInfo(99L))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.MEMBER_NOT_FOUND);
    }
}
