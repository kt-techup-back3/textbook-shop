package com.stacktion.textbook.member.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.stacktion.textbook.global.response.ApiResponse;
import com.stacktion.textbook.member.dto.LoginRequest;
import com.stacktion.textbook.member.dto.LoginResponse;
import com.stacktion.textbook.member.dto.MemberResponse;
import com.stacktion.textbook.member.dto.SignupRequest;
import com.stacktion.textbook.member.service.MemberService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "Member", description = "회원 API")
@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;

    @Operation(summary = "회원 가입")
    @SecurityRequirements
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "회원가입 성공"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "400", description = "입력값 검증 실패",
                content = @Content(mediaType = "application/json", examples = @ExampleObject(value = """
                        { "success": false, "data": { "code": "INVALID_INPUT" }, "message": "email: 올바른 이메일 형식이 아닙니다." }
                        """))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "409", description = "이메일 중복",
                content = @Content(mediaType = "application/json", examples = @ExampleObject(value = """
                        { "success": false, "data": { "code": "DUPLICATE_EMAIL" }, "message": "이미 사용 중인 이메일입니다." }
                        """)))
        })
    @PostMapping("/signup")
    public ResponseEntity<ApiResponse<MemberResponse>> signup(@Valid @RequestBody SignupRequest request) {
        MemberResponse response = memberService.signup(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(response, "회원가입이 완료되었습니다."));
    }


    @Operation(summary = "로그인", description = "로그인 성공 시 accessToken(JWT)을 발급합니다.")
    @SecurityRequirements
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "로그인 성공"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "401", description = "이메일 또는 비밀번호 불일치",
                content = @Content(mediaType = "application/json", examples = @ExampleObject(value = """
                        { "success": false, "data": { "code": "LOGIN_FAILED" }, "message": "이메일 또는 비밀번호가 올바르지 않습니다." }
                        """)))
        })
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginResponse>> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(memberService.login(request)));
    }



    /** 내 정보 조회 (로그인 필요) */
    @Operation(summary = "내 정보 조회", description = "로그인이 필요합니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "401", description = "로그인 필요 (토큰 없음 또는 만료)",
                content = @Content(mediaType = "application/json", examples = @ExampleObject(value = """
                        { "success": false, "data": { "code": "UNAUTHORIZED" }, "message": "로그인이 필요합니다." }
                        """)))
        })
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<MemberResponse>> me(@AuthenticationPrincipal Long memberId) {
        return ResponseEntity.ok(ApiResponse.ok(memberService.getMyInfo(memberId)));
    }
}
