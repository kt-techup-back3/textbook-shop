package com.stacktion.textbook.book.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.stream.Stream;

import com.stacktion.textbook.book.dto.BookCreateRequest;
import com.stacktion.textbook.book.dto.BookCreateResponse;
import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.service.AdminBookService;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.global.security.JwtTokenProvider;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import org.mockito.ArgumentCaptor;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class AdminBookControllerTest {

    private static final String ADMIN_URL = "/api/admin/books";

    private static final String VALID_REQUEST = """
            {
                "title": "Java 프로그래밍 입문",
                "author": "테스트 저자",
                "publisher": "테스트 출판사",
                "isbn": "9780000000019",
                "category": "BACKEND",
                "description": "Java 기본 문법 학습",
                "price": 28000,
                "stockQuantity": 10,
                "imageUrl": "https://example.com/book.jpg",
                "status": "ON_SALE"
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private AdminBookService adminBookService;

    // 관리자 JWT 생성
    private String createAdminToken() {
        return jwtTokenProvider.createToken(
                2L,
                "admin@stacktion.com",
                "ADMIN"
        );
    }

    // 일반 회원 JWT 생성
    private String createUserToken() {
        return jwtTokenProvider.createToken(
                1L,
                "user@test.com",
                "USER"
        );
    }

    // 관리자 교재 등록 요청
    private ResultActions performAdminRequest(String request)
            throws Exception {

        return mockMvc.perform(
                post(ADMIN_URL)
                        .header(
                                "Authorization",
                                "Bearer " + createAdminToken()
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request)
        );
    }

    // Service에 전달된 요청 DTO 확인
    private BookCreateRequest captureRequest() {

        ArgumentCaptor<BookCreateRequest> captor =
                ArgumentCaptor.forClass(BookCreateRequest.class);

        verify(adminBookService).createBook(captor.capture());

        return captor.getValue();
    }

    // API 명세 기준 공통 오류 응답 검증
    private void assertErrorResponse(
            ResultActions result,
            HttpStatus expectedStatus,
            String expectedCode,
            String expectedMessage
    ) throws Exception {

        result
                .andExpect(status().is(expectedStatus.value()))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data.code")
                        .value(expectedCode))
                .andExpect(jsonPath("$.message")
                        .value(expectedMessage));
    }

    // 01. 정상 교재 등록 및 DTO 매핑
    @Test
    @DisplayName("관리자가 정상 교재를 등록하면 201과 교재 ID 반환")
    void createsBookSuccessfully() throws Exception {

        when(adminBookService.createBook(any(BookCreateRequest.class)))
                .thenReturn(new BookCreateResponse(21L));

        performAdminRequest(VALID_REQUEST)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.bookId").value(21))
                .andExpect(jsonPath("$", hasKey("message")))
                .andExpect(jsonPath("$.message").value(nullValue()));

        BookCreateRequest request = captureRequest();

        assertThat(request.title())
                .isEqualTo("Java 프로그래밍 입문");
        assertThat(request.author())
                .isEqualTo("테스트 저자");
        assertThat(request.publisher())
                .isEqualTo("테스트 출판사");
        assertThat(request.isbn())
                .isEqualTo("9780000000019");
        assertThat(request.category())
                .isEqualTo("BACKEND");
        assertThat(request.description())
                .isEqualTo("Java 기본 문법 학습");
        assertThat(request.price()).isEqualTo(28000);
        assertThat(request.stockQuantity()).isEqualTo(10);
        assertThat(request.imageUrl())
                .isEqualTo("https://example.com/book.jpg");
        assertThat(request.status())
                .isEqualTo(Book.Status.ON_SALE);
    }

    // 02. 선택 입력값 생략
    @Test
    @DisplayName("필수 입력값만 전달해도 교재 등록 가능")
    void createsBookWithRequiredFieldsOnly() throws Exception {

        String request = """
                {
                    "title": "Java 입문",
                    "author": "테스트 저자",
                    "category": "BACKEND",
                    "price": 28000,
                    "stockQuantity": 10
                }
                """;

        when(adminBookService.createBook(any(BookCreateRequest.class)))
                .thenReturn(new BookCreateResponse(22L));

        performAdminRequest(request)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.bookId").value(22))
                .andExpect(jsonPath("$", hasKey("message")))
                .andExpect(jsonPath("$.message").value(nullValue()));

        BookCreateRequest body = captureRequest();

        assertThat(body.title()).isEqualTo("Java 입문");
        assertThat(body.author()).isEqualTo("테스트 저자");
        assertThat(body.category()).isEqualTo("BACKEND");
        assertThat(body.price()).isEqualTo(28000);
        assertThat(body.stockQuantity()).isEqualTo(10);

        assertThat(body.publisher()).isNull();
        assertThat(body.isbn()).isNull();
        assertThat(body.description()).isNull();
        assertThat(body.imageUrl()).isNull();
        assertThat(body.status()).isNull();
    }

    // 03~11. 입력값 검증 실패
    private static Stream<Arguments> invalidRequests() {

        return Stream.of(
                Arguments.of(
                        "교재명 누락",
                        VALID_REQUEST.replace(
                                "\"title\": \"Java 프로그래밍 입문\",",
                                ""
                        ),
                        "title"
                ),
                Arguments.of(
                        "저자 누락",
                        VALID_REQUEST.replace(
                                "\"author\": \"테스트 저자\",",
                                ""
                        ),
                        "author"
                ),
                Arguments.of(
                        "카테고리 누락",
                        VALID_REQUEST.replace(
                                "\"category\": \"BACKEND\",",
                                ""
                        ),
                        "category"
                ),
                Arguments.of(
                        "가격 누락",
                        VALID_REQUEST.replace(
                                "\"price\": 28000,",
                                ""
                        ),
                        "price"
                ),
                Arguments.of(
                        "음수 가격",
                        VALID_REQUEST.replace(
                                "\"price\": 28000",
                                "\"price\": -1"
                        ),
                        "price"
                ),
                Arguments.of(
                        "재고 누락",
                        VALID_REQUEST.replace(
                                "\"stockQuantity\": 10,",
                                ""
                        ),
                        "stockQuantity"
                ),
                Arguments.of(
                        "음수 재고",
                        VALID_REQUEST.replace(
                                "\"stockQuantity\": 10",
                                "\"stockQuantity\": -1"
                        ),
                        "stockQuantity"
                ),
                Arguments.of(
                        "잘못된 ISBN",
                        VALID_REQUEST.replace(
                                "9780000000019",
                                "9780000000010"
                        ),
                        "isbn"
                ),
                Arguments.of(
                        "잘못된 이미지 URL",
                        VALID_REQUEST.replace(
                                "https://example.com/book.jpg",
                                "ftp://example.com/book.jpg"
                        ),
                        "imageUrl"
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidRequests")
    @DisplayName("잘못된 입력값은 400 INVALID_INPUT 반환")
    void rejectsInvalidRequest(
            String scenario,
            String request,
            String field
    ) throws Exception {

        performAdminRequest(request)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data.code")
                        .value("INVALID_INPUT"))
                .andExpect(jsonPath("$.message")
                        .value(startsWith(field + ": ")));

        verifyNoInteractions(adminBookService);
    }

    // 12. 잘못된 판매 상태
    @Test
    @DisplayName("존재하지 않는 판매 상태는 400 INVALID_INPUT 반환")
    void rejectsInvalidStatus() throws Exception {

        String request = VALID_REQUEST.replace(
                "\"status\": \"ON_SALE\"",
                "\"status\": \"UNKNOWN\""
        );

        assertErrorResponse(
                performAdminRequest(request),
                HttpStatus.BAD_REQUEST,
                "INVALID_INPUT",
                "입력값이 올바르지 않습니다."
        );

        verifyNoInteractions(adminBookService);
    }

    // 13. 재고와 판매 상태 불일치 예외 변환
    @Test
    @DisplayName("INVALID_STOCK_STATUS 예외를 400 응답으로 변환")
    void convertsInvalidStockStatusException() throws Exception {

        when(adminBookService.createBook(any(BookCreateRequest.class)))
                .thenThrow(new CustomException(
                        ErrorCode.INVALID_STOCK_STATUS
                ));

        assertErrorResponse(
                performAdminRequest(VALID_REQUEST),
                HttpStatus.BAD_REQUEST,
                "INVALID_STOCK_STATUS",
                "재고와 판매 상태가 일치하지 않습니다."
        );

        verify(adminBookService)
                .createBook(any(BookCreateRequest.class));
    }

    // 14. ISBN 중복 예외 변환
    @Test
    @DisplayName("이미 등록된 ISBN은 409 DUPLICATE_ISBN 반환")
    void rejectsDuplicateIsbn() throws Exception {

        when(adminBookService.createBook(any(BookCreateRequest.class)))
                .thenThrow(new CustomException(
                        ErrorCode.DUPLICATE_ISBN
                ));

        assertErrorResponse(
                performAdminRequest(VALID_REQUEST),
                HttpStatus.CONFLICT,
                "DUPLICATE_ISBN",
                "이미 등록된 ISBN입니다."
        );

        verify(adminBookService)
                .createBook(any(BookCreateRequest.class));
    }

    // 15. 비로그인 접근
    @Test
    @DisplayName("토큰 없이 교재 등록 요청 시 401 반환")
    void rejectsUnauthenticatedRequest() throws Exception {

        ResultActions result = mockMvc.perform(
                post(ADMIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST)
        );

        assertErrorResponse(
                result,
                HttpStatus.UNAUTHORIZED,
                "UNAUTHORIZED",
                "로그인이 필요합니다."
        );

        verifyNoInteractions(adminBookService);
    }

    // 16. 일반 회원 접근
    @Test
    @DisplayName("일반 회원이 교재 등록 요청 시 403 반환")
    void rejectsUserRequest() throws Exception {

        ResultActions result = mockMvc.perform(
                post(ADMIN_URL)
                        .header(
                                "Authorization",
                                "Bearer " + createUserToken()
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST)
        );

        assertErrorResponse(
                result,
                HttpStatus.FORBIDDEN,
                "FORBIDDEN",
                "접근 권한이 없습니다."
        );

        verifyNoInteractions(adminBookService);
    }

    // 17. 잘못된 JWT
    @Test
    @DisplayName("잘못된 JWT로 교재 등록 요청 시 401 반환")
    void rejectsInvalidToken() throws Exception {

        ResultActions result = mockMvc.perform(
                post(ADMIN_URL)
                        .header(
                                "Authorization",
                                "Bearer abc.def.ghi"
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST)
        );

        assertErrorResponse(
                result,
                HttpStatus.UNAUTHORIZED,
                "UNAUTHORIZED",
                "로그인이 필요합니다."
        );

        verifyNoInteractions(adminBookService);
    }

    // 18. Bearer 접두사 누락
    @Test
    @DisplayName("Bearer 접두사가 없는 인증 헤더는 401 반환")
    void rejectsTokenWithoutBearerPrefix() throws Exception {

        ResultActions result = mockMvc.perform(
                post(ADMIN_URL)
                        .header(
                                "Authorization",
                                createAdminToken()
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST)
        );

        assertErrorResponse(
                result,
                HttpStatus.UNAUTHORIZED,
                "UNAUTHORIZED",
                "로그인이 필요합니다."
        );

        verifyNoInteractions(adminBookService);
    }

    // 19. 깨진 JSON
    @Test
    @DisplayName("깨진 JSON은 400 INVALID_INPUT 반환")
    void rejectsMalformedJson() throws Exception {

        assertErrorResponse(
                performAdminRequest("{ invalid"),
                HttpStatus.BAD_REQUEST,
                "INVALID_INPUT",
                "입력값이 올바르지 않습니다."
        );

        verifyNoInteractions(adminBookService);
    }

    // 20. 빈 요청 본문
    @Test
    @DisplayName("빈 요청 본문은 400 INVALID_INPUT 반환")
    void rejectsEmptyRequestBody() throws Exception {

        assertErrorResponse(
                performAdminRequest(""),
                HttpStatus.BAD_REQUEST,
                "INVALID_INPUT",
                "입력값이 올바르지 않습니다."
        );

        verifyNoInteractions(adminBookService);
    }

    // 21. 숫자 필드 타입 불일치
    @Test
    @DisplayName("가격에 숫자로 변환할 수 없는 문자열 입력 시 400 반환")
    void rejectsInvalidPriceType() throws Exception {

        String request = VALID_REQUEST.replace(
                "\"price\": 28000",
                "\"price\": \"abc\""
        );

        assertErrorResponse(
                performAdminRequest(request),
                HttpStatus.BAD_REQUEST,
                "INVALID_INPUT",
                "입력값이 올바르지 않습니다."
        );

        verifyNoInteractions(adminBookService);
    }
}