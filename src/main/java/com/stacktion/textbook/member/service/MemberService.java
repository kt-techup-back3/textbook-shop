package com.stacktion.textbook.member.service;

import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.global.security.JwtTokenProvider;
import com.stacktion.textbook.member.dto.LoginRequest;
import com.stacktion.textbook.member.dto.LoginResponse;
import com.stacktion.textbook.member.dto.MemberResponse;
import com.stacktion.textbook.member.dto.SignupRequest;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.member.repository.MemberRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberService {

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    @Transactional
    public MemberResponse signup(SignupRequest request) {
        // 1. 이메일 중복이면 409 DUPLICATE_EMAIL
        if (memberRepository.existsByEmail(request.getEmail())) {
            throw new CustomException(ErrorCode.DUPLICATE_EMAIL);
        }

        // 2. 비밀번호를 암호화해서 저장
        Member member = Member.builder()
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .name(request.getName())
                .build();

        return MemberResponse.from(memberRepository.save(member));
    }

    public LoginResponse login(LoginRequest request) {
        // 1. 이메일로 회원 찾기 (없으면 401 LOGIN_FAILED)
        Member member = memberRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new CustomException(ErrorCode.LOGIN_FAILED));

        // 2. 입력한 비밀번호와 암호화된 비밀번호 비교 (다르면 401 LOGIN_FAILED)
        if (!passwordEncoder.matches(request.getPassword(), member.getPassword())) {
            throw new CustomException(ErrorCode.LOGIN_FAILED);
        }

        // 3. 토큰 발급
        String token = jwtTokenProvider.createToken(member.getId(), member.getEmail(), member.getRole());
        return new LoginResponse(token, "Bearer");
    }

    public MemberResponse getMyInfo(Long memberId) {
        return memberRepository.findById(memberId)
                .map(MemberResponse::from)
                .orElseThrow(() -> new CustomException(ErrorCode.MEMBER_NOT_FOUND));
    }
}
