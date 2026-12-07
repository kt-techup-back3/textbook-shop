package com.stacktion.textbook.member.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.member.repository.MemberRepository;

import lombok.extern.slf4j.Slf4j;

/**
 * 서버가 켜질 때 관리자(ADMIN) 계정을 1개 자동으로 만들어 줍니다.
 *
 * - 회원가입 API로는 항상 USER만 만들어지기 때문에, 관리자 계정은 여기서만 생성합니다.
 * - 비밀번호는 코드에 적지 않고, 각자 application-local.yml 에 적습니다. (GitHub에 안 올라감)
 *     app:
 *       admin:
 *         email: admin@stacktion.com
 *         password: 내가_정한_관리자_비밀번호
 * - 비밀번호 설정이 없으면(테스트·GitHub Actions 등) 관리자 계정을 만들지 않고 넘어갑니다.
 * - 같은 이메일의 계정이 이미 있으면 다시 만들지 않습니다.
 */
@Slf4j
@Component
public class AdminAccountInitializer implements ApplicationRunner {

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;

    public AdminAccountInitializer(
            MemberRepository memberRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.admin.email:admin@stacktion.com}") String adminEmail,
            @Value("${app.admin.password:}") String adminPassword) {
        this.memberRepository = memberRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (adminPassword == null || adminPassword.isBlank()) {
            log.info("[관리자 계정] app.admin.password 설정이 없어 관리자 계정을 만들지 않습니다.");
            return;
        }

        if (memberRepository.existsByEmail(adminEmail)) {
            log.info("[관리자 계정] {} 계정이 이미 있어 새로 만들지 않습니다.", adminEmail);
            return;
        }

        Member admin = Member.builder()
                .email(adminEmail)
                .password(passwordEncoder.encode(adminPassword))
                .name("관리자")
                .role("ADMIN")
                .build();
        memberRepository.save(admin);
        log.info("[관리자 계정] {} 관리자 계정을 만들었습니다.", adminEmail);
    }
}
