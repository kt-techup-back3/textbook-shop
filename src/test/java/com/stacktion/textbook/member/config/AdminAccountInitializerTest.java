package com.stacktion.textbook.member.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.member.repository.MemberRepository;

@ExtendWith(MockitoExtension.class)
class AdminAccountInitializerTest {

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Test
    @DisplayName("관리자 계정이 없으면 ADMIN 권한, 암호화된 비밀번호로 만든다")
    void createAdmin_whenNotExists() {
        // given
        AdminAccountInitializer initializer = new AdminAccountInitializer(
                memberRepository, passwordEncoder, "admin@stacktion.com", "adminPass123");
        when(memberRepository.existsByEmail("admin@stacktion.com")).thenReturn(false);
        when(passwordEncoder.encode("adminPass123")).thenReturn("ENCODED_ADMIN_PASSWORD");

        // when
        initializer.run(null);

        // then
        ArgumentCaptor<Member> captor = ArgumentCaptor.forClass(Member.class);
        verify(memberRepository).save(captor.capture());
        Member admin = captor.getValue();

        assertThat(admin.getEmail()).isEqualTo("admin@stacktion.com");
        assertThat(admin.getRole()).isEqualTo("ADMIN");
        assertThat(admin.getPassword()).isEqualTo("ENCODED_ADMIN_PASSWORD");
    }

    @Test
    @DisplayName("같은 이메일의 계정이 이미 있으면 다시 만들지 않는다")
    void skip_whenAlreadyExists() {
        // given
        AdminAccountInitializer initializer = new AdminAccountInitializer(
                memberRepository, passwordEncoder, "admin@stacktion.com", "adminPass123");
        when(memberRepository.existsByEmail("admin@stacktion.com")).thenReturn(true);

        // when
        initializer.run(null);

        // then
        verify(memberRepository, never()).save(any(Member.class));
    }

    @Test
    @DisplayName("비밀번호 설정이 없으면 관리자 계정을 만들지 않는다 (테스트·CI 환경)")
    void skip_whenPasswordNotSet() {
        // given
        AdminAccountInitializer initializer = new AdminAccountInitializer(
                memberRepository, passwordEncoder, "admin@stacktion.com", "");

        // when
        initializer.run(null);

        // then
        verify(memberRepository, never()).existsByEmail(any());
        verify(memberRepository, never()).save(any(Member.class));
    }
}
