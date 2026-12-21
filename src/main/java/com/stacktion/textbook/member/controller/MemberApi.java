package com.stacktion.textbook.member.controller;

import com.stacktion.textbook.global.config.LoginRequiredErrors;
import com.stacktion.textbook.global.config.SwaggerExamples;
import com.stacktion.textbook.global.response.ApiResponse;
import com.stacktion.textbook.member.dto.LoginRequest;
import com.stacktion.textbook.member.dto.LoginResponse;
import com.stacktion.textbook.member.dto.MemberResponse;
import com.stacktion.textbook.member.dto.SignupRequest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import org.springframework.http.ResponseEntity;

/**
 * 회원 API의 Swagger 설명만 모아 둔 인터페이스입니다.
 * - 실제 동작은 MemberController 에 있어요.
 * - 회원가입·로그인은 토큰 없이 부르는 API라 @SecurityRequirements 로 자물쇠 표시를 뺐어요.
 * - 내 정보 조회의 401(로그인 필요)은 @LoginRequiredErrors 가 붙여 줘요.
 */
public interface MemberApi {

    @Operation(
            summary = "회원가입",
            description = """
                    이메일·비밀번호·이름으로 가입합니다. 로그인 없이 부를 수 있습니다.
                    - 비밀번호는 BCrypt 로 암호화해서 저장합니다.
                    - 가입한 회원의 권한은 항상 USER 입니다. (관리자는 회원가입으로 만들 수 없음)
                    - 이미 가입된 이메일이면 409 DUPLICATE_EMAIL 입니다.
                    """
    )
    @SecurityRequirements
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "201",
                description = "회원가입 성공",
                content = @Content(
                        mediaType = "application/json",
                        examples = @ExampleObject(value = """
                                {
                                  "success": true,
                                  "data": {
                                    "id": 7,
                                    "email": "student@example.com",
                                    "name": "홍길동",
                                    "role": "USER"
                                  },
                                  "message": "회원가입이 완료되었습니다."
                                }
                                """)
                )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "400",
                description = "잘못된 입력값",
                content = @Content(
                        mediaType = "application/json",
                        examples = {
                                @ExampleObject(
                                        name = "이메일 형식 오류",
                                        value = """
                                                {
                                                  "success": false,
                                                  "data": {
                                                    "code": "INVALID_INPUT"
                                                  },
                                                  "message": "email: 올바른 이메일 형식이 아닙니다."
                                                }
                                                """
                                ),
                                @ExampleObject(
                                        name = "비밀번호 8자 미만",
                                        value = """
                                                {
                                                  "success": false,
                                                  "data": {
                                                    "code": "INVALID_INPUT"
                                                  },
                                                  "message": "password: 비밀번호는 8자 이상 30자 이하여야 합니다."
                                                }
                                                """
                                ),
                                @ExampleObject(
                                        name = "이름 누락",
                                        value = """
                                                {
                                                  "success": false,
                                                  "data": {
                                                    "code": "INVALID_INPUT"
                                                  },
                                                  "message": "name: 이름은 필수입니다."
                                                }
                                                """
                                ),
                                @ExampleObject(
                                        name = "JSON 형식 오류",
                                        value = SwaggerExamples.INVALID_INPUT
                                )
                        }
                )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "409",
                description = "이미 가입된 이메일",
                content = @Content(
                        mediaType = "application/json",
                        examples = @ExampleObject(value = """
                                {
                                  "success": false,
                                  "data": {
                                    "code": "DUPLICATE_EMAIL"
                                  },
                                  "message": "이미 사용 중인 이메일입니다."
                                }
                                """)
                )
        )
    })
    ResponseEntity<ApiResponse<MemberResponse>> signup(SignupRequest request);

    @Operation(
            summary = "로그인",
            description = """
                    로그인에 성공하면 accessToken(JWT)을 발급합니다. 로그인 없이 부를 수 있습니다.
                    - 이후 요청에는 Authorization: Bearer {accessToken} 헤더를 붙입니다.
                    - 토큰은 발급 후 1시간 동안 유효합니다.
                    - 이메일이 없는 경우와 비밀번호가 틀린 경우 모두 같은 401 LOGIN_FAILED 를 돌려줍니다. (가입된 이메일을 알아낼 수 없도록)
                    """
    )
    @SecurityRequirements
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "200",
                description = "로그인 성공",
                content = @Content(
                        mediaType = "application/json",
                        examples = @ExampleObject(value = """
                                {
                                  "success": true,
                                  "data": {
                                    "accessToken": "eyJhbGciOiJIUzI1NiJ9.(예시).(예시)",
                                    "tokenType": "Bearer"
                                  },
                                  "message": null
                                }
                                """)
                )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "400",
                description = "잘못된 입력값",
                content = @Content(
                        mediaType = "application/json",
                        examples = {
                                @ExampleObject(
                                        name = "이메일 누락",
                                        value = """
                                                {
                                                  "success": false,
                                                  "data": {
                                                    "code": "INVALID_INPUT"
                                                  },
                                                  "message": "email: 이메일은 필수입니다."
                                                }
                                                """
                                ),
                                @ExampleObject(
                                        name = "비밀번호 누락",
                                        value = """
                                                {
                                                  "success": false,
                                                  "data": {
                                                    "code": "INVALID_INPUT"
                                                  },
                                                  "message": "password: 비밀번호는 필수입니다."
                                                }
                                                """
                                )
                        }
                )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "401",
                description = "이메일 또는 비밀번호 불일치",
                content = @Content(
                        mediaType = "application/json",
                        examples = @ExampleObject(value = """
                                {
                                  "success": false,
                                  "data": {
                                    "code": "LOGIN_FAILED"
                                  },
                                  "message": "이메일 또는 비밀번호가 올바르지 않습니다."
                                }
                                """)
                )
        )
    })
    ResponseEntity<ApiResponse<LoginResponse>> login(LoginRequest request);

    @Operation(
            summary = "내 정보 조회",
            description = """
                    로그인이 필요합니다. 토큰에 담긴 회원 ID로 내 정보를 조회합니다.
                    - 회원 ID는 토큰에서만 꺼내고, 주소나 본문으로 받지 않습니다. (다른 사람 정보를 볼 수 없음)
                    """
    )
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "200",
                description = "조회 성공",
                content = @Content(
                        mediaType = "application/json",
                        examples = @ExampleObject(value = """
                                {
                                  "success": true,
                                  "data": {
                                    "id": 7,
                                    "email": "student@example.com",
                                    "name": "홍길동",
                                    "role": "USER"
                                  },
                                  "message": null
                                }
                                """)
                )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "404",
                description = "회원 없음 (토큰의 회원이 DB에 없는 경우)",
                content = @Content(
                        mediaType = "application/json",
                        examples = @ExampleObject(value = """
                                {
                                  "success": false,
                                  "data": {
                                    "code": "MEMBER_NOT_FOUND"
                                  },
                                  "message": "회원을 찾을 수 없습니다."
                                }
                                """)
                )
        )
    })
    @LoginRequiredErrors
    ResponseEntity<ApiResponse<MemberResponse>> me(Long memberId);
}
