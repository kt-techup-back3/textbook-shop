package com.stacktion.textbook.book.controller;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import java.util.stream.Stream;
import com.stacktion.textbook.book.dto.BookCreateRequest;
import com.stacktion.textbook.book.dto.BookCreateResponse;
import com.stacktion.textbook.book.dto.BookStatusUpdateRequest;
import com.stacktion.textbook.book.dto.BookStatusUpdateResponse;
import com.stacktion.textbook.book.dto.BookUpdateRequest;
import com.stacktion.textbook.book.dto.BookUpdateResponse;
import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.service.AdminBookService;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.global.security.JwtTokenProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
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
    // 관리자 교재 수정 요청
    private ResultActions performUpdate(String request) throws Exception {
        return mockMvc.perform(patch(ADMIN_URL + "/21")
                .header("Authorization", "Bearer " + createAdminToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(request));
    }
    private BookUpdateRequest captureUpdateRequest() {
        ArgumentCaptor<BookUpdateRequest> captor =
                ArgumentCaptor.forClass(BookUpdateRequest.class);
        verify(adminBookService).updateBook(eq(21L), captor.capture());
        return captor.getValue();
    }
    private void stubUpdateSuccess() {
        when(adminBookService.updateBook(eq(21L), any(BookUpdateRequest.class)))
                .thenReturn(new BookUpdateResponse(21L));
    }
    // 22. 전체 수정 요청 매핑
    @Test
    @DisplayName("관리자 교재 전체 수정 요청은 200과 교재 ID 반환")
    void updatesAllFields() throws Exception {
        stubUpdateSuccess();
        performUpdate("""
                {"title":"Java 심화", "author":"저자", "publisher":"출판사",
                 "isbn":"9780000000019", "category":"BACKEND",
                 "description":"설명", "price":30000,
                 "imageUrl":"https://example.com/new.jpg"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.bookId").value(21))
                .andExpect(jsonPath("$", hasKey("message")))
                .andExpect(jsonPath("$.message").value(nullValue()));
        BookUpdateRequest body = captureUpdateRequest();
        assertThat(body.getTitle()).isEqualTo("Java 심화");
        assertThat(body.getAuthor()).isEqualTo("저자");
        assertThat(body.getPublisher()).isEqualTo("출판사");
        assertThat(body.getIsbn()).isEqualTo("9780000000019");
        assertThat(body.getCategory()).isEqualTo("BACKEND");
        assertThat(body.getDescription()).isEqualTo("설명");
        assertThat(body.getPrice()).isEqualTo(30000);
        assertThat(body.getImageUrl()).isEqualTo("https://example.com/new.jpg");
        assertThat(new boolean[]{body.isTitleProvided(), body.isAuthorProvided(),
                body.isPublisherProvided(), body.isIsbnProvided(),
                body.isCategoryProvided(), body.isDescriptionProvided(),
                body.isPriceProvided(), body.isImageUrlProvided()}).containsOnly(true);
    }
    // 23. 생략과 명시적 null 구분
    @Test
    @DisplayName("부분 수정에서 생략과 명시적 null을 구분")
    void mapsPartialUpdate() throws Exception {
        stubUpdateSuccess();
        performUpdate("""
                {"price":30000,"publisher":null}
                """).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookId").value(21));
        BookUpdateRequest body = captureUpdateRequest();
        assertThat(body.getPrice()).isEqualTo(30000);
        assertThat(body.isPriceProvided()).isTrue();
        assertThat(body.getPublisher()).isNull();
        assertThat(body.isPublisherProvided()).isTrue();
        assertThat(new boolean[]{body.isTitleProvided(), body.isAuthorProvided(),
                body.isIsbnProvided(), body.isCategoryProvided(),
                body.isDescriptionProvided(), body.isImageUrlProvided()}).containsOnly(false);
    }
    // 24. 선택 입력값 삭제
    @Test
    @DisplayName("선택 입력값을 null로 삭제 가능")
    void clearsOptionalFields() throws Exception {
        stubUpdateSuccess();
        performUpdate("""
                {"publisher":null,"isbn":null,"description":null,"imageUrl":null}
                """).andExpect(status().isOk());
        BookUpdateRequest body = captureUpdateRequest();
        assertThat(body.getPublisher()).isNull();
        assertThat(body.getIsbn()).isNull();
        assertThat(body.getDescription()).isNull();
        assertThat(body.getImageUrl()).isNull();
        assertThat(new boolean[]{body.isPublisherProvided(), body.isIsbnProvided(),
                body.isDescriptionProvided(), body.isImageUrlProvided()}).containsOnly(true);
    }
    // 25. 필수 필드 검증과 오류 메시지
    private static Stream<Arguments> invalidUpdateFields() {
        return Stream.of(
                Arguments.of("{\"title\":null}", "title: 교재명은 비워 둘 수 없습니다."),
                Arguments.of("{\"author\":\" \"}", "author: 저자는 비워 둘 수 없습니다."),
                Arguments.of("{\"category\":null}", "category: 카테고리는 비워 둘 수 없습니다."),
                Arguments.of("{\"price\":null}", "price: 가격은 비워 둘 수 없습니다."),
                Arguments.of("{\"price\":-1}", "price: 가격은 0 이상이어야 합니다."));
    }
    @ParameterizedTest
    @MethodSource("invalidUpdateFields")
    @DisplayName("잘못된 수정 필드는 400과 필드 오류 메시지 반환")
    void rejectsInvalidUpdateFields(String request, String message) throws Exception {
        assertErrorResponse(performUpdate(request), HttpStatus.BAD_REQUEST,
                "INVALID_INPUT", message);
        verifyNoInteractions(adminBookService);
    }
    // 26. 역직렬화 오류 및 빈 수정 요청
    private static Stream<String> invalidUpdateBodies() {
        return Stream.of("{}", "", "null", "[]", "{ invalid",
                "{\"price\":\"abc\"}", "{\"price\":30000,\"stockQuantity\":10}",
                "{\"price\":30000,\"status\":\"INACTIVE\"}", "{\"price\":30000,\"version\":1}",
                "{\"price\":30000,\"titleProvided\":true}");
    }
    @ParameterizedTest
    @MethodSource("invalidUpdateBodies")
    @DisplayName("빈 요청 및 수정 불가 입력은 400 반환")
    void rejectsInvalidUpdateBodies(String request) throws Exception {
        assertErrorResponse(performUpdate(request), HttpStatus.BAD_REQUEST,
                "INVALID_INPUT", "입력값이 올바르지 않습니다.");
        verifyNoInteractions(adminBookService);
    }
    // 27. 다중 검증 오류의 순서는 보장하지 않음
    @Test
    @DisplayName("복수 검증 위반은 400 INVALID_INPUT 반환")
    void rejectsMultipleUpdateViolations() throws Exception {
        performUpdate("{\"title\":\"" + " ".repeat(201) + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data.code").value("INVALID_INPUT"));
        verifyNoInteractions(adminBookService);
    }
    // 28. 경로 변수 타입 오류
    @Test
    @DisplayName("숫자가 아닌 교재 ID는 400 반환")
    void rejectsInvalidBookId() throws Exception {
        assertErrorResponse(mockMvc.perform(patch(ADMIN_URL + "/abc")
                .header("Authorization", "Bearer " + createAdminToken())
                .contentType(MediaType.APPLICATION_JSON).content("{\"price\":30000}")),
                HttpStatus.BAD_REQUEST, "INVALID_INPUT", "입력값이 올바르지 않습니다.");
        verifyNoInteractions(adminBookService);
    }
    // 29. 인증 및 인가 검증
    private static Stream<Arguments> updateAuthCases() {
        return Stream.of(
                Arguments.of("none", HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "로그인이 필요합니다."),
                Arguments.of("user", HttpStatus.FORBIDDEN, "FORBIDDEN", "접근 권한이 없습니다."),
                Arguments.of("invalid", HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "로그인이 필요합니다."));
    }
    @ParameterizedTest
    @MethodSource("updateAuthCases")
    @DisplayName("관리자 권한 없는 수정 요청 거부")
    void rejectsUnauthorizedUpdate(String tokenType, HttpStatus expectedStatus,
            String code, String message) throws Exception {
        var request = patch(ADMIN_URL + "/21")
                .contentType(MediaType.APPLICATION_JSON).content("{\"price\":30000}");
        if ("user".equals(tokenType)) {
            request.header("Authorization", "Bearer " + createUserToken());
        } else if ("invalid".equals(tokenType)) {
            request.header("Authorization", "Bearer abc.def.ghi");
        }
        assertErrorResponse(mockMvc.perform(request), expectedStatus, code, message);
        verifyNoInteractions(adminBookService);
    }
    // 30~31. 비즈니스 예외 응답
    private static Stream<Arguments> updateErrors() {
        return Stream.of(
                Arguments.of(ErrorCode.BOOK_NOT_FOUND, HttpStatus.NOT_FOUND, "교재를 찾을 수 없습니다."),
                Arguments.of(ErrorCode.DUPLICATE_ISBN, HttpStatus.CONFLICT, "이미 등록된 ISBN입니다."));
    }
    @ParameterizedTest
    @MethodSource("updateErrors")
    @DisplayName("교재 수정 비즈니스 예외를 공통 응답으로 변환")
    void convertsUpdateErrors(ErrorCode code, HttpStatus expectedStatus, String message) throws Exception {
        when(adminBookService.updateBook(eq(21L), any(BookUpdateRequest.class)))
                .thenThrow(new CustomException(code));
        assertErrorResponse(performUpdate("{\"isbn\":\"9780000000019\"}"),
                expectedStatus, code.name(), message);
        captureUpdateRequest();
    }
    // 32. 낙관적 락 충돌 응답
    @Test
    @DisplayName("낙관적 락 충돌은 409 CONCURRENT_UPDATE 반환")
    void convertsOptimisticLockConflict() throws Exception {
        when(adminBookService.updateBook(eq(21L), any(BookUpdateRequest.class)))
                .thenThrow(new ObjectOptimisticLockingFailureException(Book.class, 21L));
        assertErrorResponse(performUpdate("{\"price\":30000}"), HttpStatus.CONFLICT,
                "CONCURRENT_UPDATE", "다른 요청과 동시에 수정되어 처리하지 못했습니다. 다시 시도해 주세요.");
        captureUpdateRequest();
    }
    // 33. 실제 Spring Jackson의 등록/수정 숫자 변환 정책 비교
    @ParameterizedTest
    @MethodSource("coercionValues")
    @DisplayName("등록과 수정의 가격 타입 변환 정책 일치")
    void comparesPriceCoercion(String value) throws Exception {
        // 실제 Jackson 설정에 따른 등록 및 수정 응답 비교
        when(adminBookService.createBook(any(BookCreateRequest.class)))
                .thenReturn(new BookCreateResponse(21L));
        when(adminBookService.updateBook(eq(21L), any(BookUpdateRequest.class)))
                .thenReturn(new BookUpdateResponse(21L));
        int createStatus = performAdminRequest(VALID_REQUEST.replace("28000", value))
                .andReturn().getResponse().getStatus();
        int updateStatus = performUpdate("{\"price\":" + value + "}")
                .andReturn().getResponse().getStatus();
        assertThat(createStatus).isIn(201, 400);
        if (createStatus == 201) {
            assertThat(updateStatus).isEqualTo(200);
            assertThat(captureUpdateRequest().getPrice()).isEqualTo(captureRequest().price());
        } else {
            assertThat(updateStatus).isEqualTo(400);
            verifyNoInteractions(adminBookService);
        }
    }
    private static Stream<String> coercionValues() {
        return Stream.of("\"30000\"", "12.5");
    }

    private static final String STATUS_URL = ADMIN_URL + "/21/status";

    private ResultActions performStatusUpdate(String body) throws Exception {
        return mockMvc.perform(patch(STATUS_URL)
                .header("Authorization", "Bearer " + createAdminToken())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private BookStatusUpdateRequest captureStatusRequest() {
        ArgumentCaptor<BookStatusUpdateRequest> captor =
                ArgumentCaptor.forClass(BookStatusUpdateRequest.class);
        verify(adminBookService).updateBookStatus(eq(21L), captor.capture());
        return captor.getValue();
    }

    // 34. 판매 중지 및 재개
    @ParameterizedTest
    @EnumSource(value = Book.Status.class,
            names = {"INACTIVE", "ON_SALE"})
    @DisplayName("판매 상태 변경 성공 및 DTO 매핑")
    void updatesBookStatus(Book.Status requested) throws Exception {
        when(adminBookService.updateBookStatus(eq(21L), any(BookStatusUpdateRequest.class)))
                .thenReturn(new BookStatusUpdateResponse(21L, requested));
        performStatusUpdate("{\"status\":\"" + requested.name() + "\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.bookId").value(21))
                .andExpect(jsonPath("$.data.status").value(requested.name()))
                .andExpect(jsonPath("$", hasKey("message")))
                .andExpect(jsonPath("$.message").value(nullValue()));
        assertThat(captureStatusRequest().status()).isEqualTo(requested);
    }

    // 35. 필수 상태값 검증
    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"status\":null}"})
    @DisplayName("상태값 누락 및 null은 400 반환")
    void rejectsMissingStatus(String body) throws Exception {
        assertErrorResponse(performStatusUpdate(body), HttpStatus.BAD_REQUEST,
                "INVALID_INPUT", "status: 판매 상태는 필수입니다.");
        verifyNoInteractions(adminBookService);
    }

    // 36. 역직렬화 오류
    @ParameterizedTest
    @ValueSource(strings = {
            "{\"status\":\"UNKNOWN\"}", "", "{ invalid", "null", "[]"})
    @DisplayName("잘못된 상태값 및 요청 본문은 400 반환")
    void rejectsInvalidStatusBody(String body) throws Exception {
        assertErrorResponse(performStatusUpdate(body), HttpStatus.BAD_REQUEST,
                "INVALID_INPUT", "입력값이 올바르지 않습니다.");
        verifyNoInteractions(adminBookService);
    }

    // 37. 허용되지 않은 필드
    @ParameterizedTest
    @ValueSource(strings = {
            "{\"status\":\"INACTIVE\",\"stockQuantity\":100}",
            "{\"status\":\"INACTIVE\",\"price\":30000}",
            "{\"status\":\"INACTIVE\",\"version\":1}",
            "{\"stockQuantity\":100,\"status\":\"INACTIVE\"}"})
    @DisplayName("상태 외 필드가 포함되면 400 반환")
    void rejectsUnknownStatusFields(String body) throws Exception {
        assertErrorResponse(performStatusUpdate(body), HttpStatus.BAD_REQUEST,
                "INVALID_INPUT", "입력값이 올바르지 않습니다.");
        verifyNoInteractions(adminBookService);
    }

    // 38. 문자열 이외의 상태값 및 비정확한 Enum 이름 거부
    @ParameterizedTest
    @ValueSource(strings = {
            "{\"status\":0}",
            "{\"status\":1}",
            "{\"status\":2}",
            "{\"status\":\"0\"}",
            "{\"status\":\"1\"}",
            "{\"status\":\"2\"}",
            "{\"status\":true}",
            "{\"status\":[\"ON_SALE\"]}",
            "{\"status\":{}}",
            "{\"status\":\"on_sale\"}",
            "{\"status\":\" ON_SALE \"}"})
    @DisplayName("허용되지 않는 상태 입력은 400 반환")
    void rejectsInvalidStatusTypes(String body) throws Exception {
        assertErrorResponse(performStatusUpdate(body), HttpStatus.BAD_REQUEST,
                "INVALID_INPUT", "입력값이 올바르지 않습니다.");
        verifyNoInteractions(adminBookService);
    }

    // 39. 인증 및 인가
    @ParameterizedTest
    @MethodSource("updateAuthCases")
    @DisplayName("관리자 권한 없는 상태 변경 요청 거부")
    void rejectsUnauthorizedStatusUpdate(String tokenType, HttpStatus expectedStatus,
            String code, String message) throws Exception {
        var request = patch(STATUS_URL).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"INACTIVE\"}");
        if ("user".equals(tokenType)) {
            request.header("Authorization", "Bearer " + createUserToken());
        } else if ("invalid".equals(tokenType)) {
            request.header("Authorization", "Bearer abc.def.ghi");
        }
        assertErrorResponse(mockMvc.perform(request), expectedStatus, code, message);
        verifyNoInteractions(adminBookService);
    }

    // 40. 비즈니스 예외 변환
    private static Stream<Arguments> statusUpdateErrors() {
        return Stream.of(
                Arguments.of(Book.Status.SOLD_OUT, ErrorCode.INVALID_INPUT,
                        HttpStatus.BAD_REQUEST, "입력값이 올바르지 않습니다."),
                Arguments.of(Book.Status.ON_SALE, ErrorCode.INVALID_STOCK_STATUS,
                        HttpStatus.BAD_REQUEST, "재고와 판매 상태가 일치하지 않습니다."),
                Arguments.of(Book.Status.INACTIVE, ErrorCode.BOOK_NOT_FOUND,
                        HttpStatus.NOT_FOUND, "교재를 찾을 수 없습니다."));
    }

    @ParameterizedTest
    @MethodSource("statusUpdateErrors")
    @DisplayName("판매 상태 변경 비즈니스 예외를 공통 응답으로 변환")
    void convertsStatusUpdateErrors(Book.Status requested, ErrorCode code,
            HttpStatus expectedStatus, String message) throws Exception {
        when(adminBookService.updateBookStatus(eq(21L), any(BookStatusUpdateRequest.class)))
                .thenThrow(new CustomException(code));
        assertErrorResponse(performStatusUpdate("{\"status\":\"" + requested.name() + "\"}"),
                expectedStatus, code.name(), message);
        assertThat(captureStatusRequest().status()).isEqualTo(requested);
    }

    // 41. 낙관적 락 충돌
    @Test
    @DisplayName("판매 상태 변경 중 낙관적 락 충돌은 409 반환")
    void convertsStatusOptimisticLockConflict() throws Exception {
        when(adminBookService.updateBookStatus(eq(21L), any(BookStatusUpdateRequest.class)))
                .thenThrow(new ObjectOptimisticLockingFailureException(Book.class, 21L));
        assertErrorResponse(performStatusUpdate("{\"status\":\"INACTIVE\"}"),
                HttpStatus.CONFLICT, "CONCURRENT_UPDATE",
                "다른 요청과 동시에 수정되어 처리하지 못했습니다. 다시 시도해 주세요.");
        assertThat(captureStatusRequest().status()).isEqualTo(Book.Status.INACTIVE);
    }
}
