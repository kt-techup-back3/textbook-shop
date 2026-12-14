package com.stacktion.textbook.book.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.stacktion.textbook.book.dto.BookStockAddResponse;
import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.service.AdminBookStockService;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.global.security.JwtTokenProvider;

@SpringBootTest
@AutoConfigureMockMvc
class AdminBookStockControllerTest {

    private static final String STOCK_URL = "/api/admin/books/21/stock";

    private static final String VALID_ADD_REQUEST = """
            { "addQuantity": 5 }
            """;

    private static final String VALID_UPDATE_REQUEST = """
            { "stockQuantity": 5 }
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private AdminBookStockService adminBookStockService;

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

    // 관리자 교재 추가 요청
    private ResultActions performStockRequest(String token, String body)
            throws Exception {

        return mockMvc.perform(
                patch(STOCK_URL)
                        .header(
                                "Authorization",
                                "Bearer " + token
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
        );
    }

    // 관리자 교재 수정 요청
    private ResultActions performUpdateStockRequest(String token, String body)
            throws Exception {

        return mockMvc.perform(
                put(STOCK_URL)
                        .header(
                                "Authorization",
                                "Bearer " + token
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
        );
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


    // 1. 정상 재고 추가
    @Test
    @DisplayName("관리자가 재고를 추가 / 200, 변경된 재고 반환")
    void addStockSuccessfully() throws Exception {

        // given
        when(adminBookStockService.addStock(21L, 5))
                .thenReturn(new BookStockAddResponse(21L, 15, Book.Status.ON_SALE));

        // when
        ResultActions result = performStockRequest(createAdminToken(), VALID_ADD_REQUEST);

        // then
        result.andExpect(status().isOk())
              .andExpect(jsonPath("$.success").value(true))
              .andExpect(jsonPath("$.data.bookId").value(21))
              .andExpect(jsonPath("$.data.stockQuantity").value(15))
              .andExpect(jsonPath("$.data.status").value("ON_SALE"));
    }

    // 2. 정상 재고 추가(최솟값 1)
    @Test
    @DisplayName("최소 수량 1개 추가 / 200 반환")
    void addMinStockSuccessfully() throws Exception {

        // given
        when(adminBookStockService.addStock(21L, 1))
                .thenReturn(new BookStockAddResponse(21L, 11, Book.Status.ON_SALE));

        // when
        ResultActions result = performStockRequest(createAdminToken(), """
                { "addQuantity": 1 }
                """);

        // then
        result.andExpect(status().isOk())
              .andExpect(jsonPath("$.success").value(true))
              .andExpect(jsonPath("$.data.bookId").value(21))
              .andExpect(jsonPath("$.data.stockQuantity").value(11))
              .andExpect(jsonPath("$.data.status").value("ON_SALE"));
    }

    // 3. 정상 재고 추가(최댓값 100)
    @Test
    @DisplayName("최대 수량 100개 추가 / 200 반환")
    void addMaxStockSuccessfully() throws Exception {

        // given
        when(adminBookStockService.addStock(21L, 100))
                .thenReturn(new BookStockAddResponse(21L, 110, Book.Status.ON_SALE));

        // when
        ResultActions result = performStockRequest(createAdminToken(), """
                { "addQuantity": 100 }
                """);

        // then
        result.andExpect(status().isOk())
              .andExpect(jsonPath("$.success").value(true))
              .andExpect(jsonPath("$.data.bookId").value(21))
              .andExpect(jsonPath("$.data.stockQuantity").value(110))
              .andExpect(jsonPath("$.data.status").value("ON_SALE"));
    }


    // 4. 비정상적인 재고 추가(수량 0 추가)
    @Test
    @DisplayName("0개 수량 추가 / 400 INVALID_INPUT 반환")
    void rejectsZeroQuantity() throws Exception {

        // when
        ResultActions result = performStockRequest(createAdminToken(), """
                { "addQuantity": 0 }
                """);

        // then
        assertErrorResponse(
                result,
                HttpStatus.BAD_REQUEST,
                "INVALID_INPUT",
                "addQuantity: 수량은 최소 1개 이상이어야 합니다."
        );

        verifyNoInteractions(adminBookStockService);
    }

    // 5. 비정상적인 재고 추가(수량 100 초과값 추가)
    @Test
    @DisplayName("100개 초과 수량 추가 / 400 INVALID_INPUT 반환")
    void rejectsQuantityOverMax() throws Exception {

        // when
        ResultActions result = performStockRequest(createAdminToken(), """
                { "addQuantity": 101 }
                """);

        // then
        assertErrorResponse(
                result,
                HttpStatus.BAD_REQUEST,
                "INVALID_INPUT",
                "addQuantity: 한 번에 추가할 수 있는 수량은 최대 100개 입니다."
        );

        verifyNoInteractions(adminBookStockService);
    }

    // 6. 재고에 값을 넣지 않음
    @Test
    @DisplayName("수량 누락 / 400 INVALID_INPUT 반환")
    void rejectsMissingQuantity() throws Exception {

        // when
        ResultActions result = performStockRequest(createAdminToken(), """
                { }
                """);

        // then
        assertErrorResponse(
                result,
                HttpStatus.BAD_REQUEST,
                "INVALID_INPUT",
                "addQuantity: 추가할 수량은 필수입니다."
        );

        verifyNoInteractions(adminBookStockService);
    }

    // 7. 재고에 숫자가 아닌 다른 값을 넣음
    @Test
    @DisplayName("숫자가 아닌 수량 추가 / 400 INVALID_INPUT 반환")
    void rejectsNonNumericQuantity() throws Exception {

        // when
        ResultActions result = performStockRequest(createAdminToken(), """
                { "addQuantity": "abc" }
                """);

        // then
        assertErrorResponse(
                result,
                HttpStatus.BAD_REQUEST,
                "INVALID_INPUT",
                "입력값이 올바르지 않습니다."
        );

        verifyNoInteractions(adminBookStockService);
    }


    // 8. 비로그인 접근
    @Test
    @DisplayName("토큰 없이 교재 재고 추가 / 401 UNAUTHORIZED 반환")
    void rejectsUnauthenticatedRequest() throws Exception {

        ResultActions result = mockMvc.perform(
                patch(STOCK_URL)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_ADD_REQUEST)
        );
        assertErrorResponse(
                result,
                HttpStatus.UNAUTHORIZED,
                "UNAUTHORIZED",
                "로그인이 필요합니다.");

        verifyNoInteractions(adminBookStockService);
    }

    // 9. 일반 회원 접근
    @Test
    @DisplayName("일반 회원이 교재 재고 추가 / 403 FORBIDDEN 반환")
    void rejectsUserRequest() throws Exception {

        ResultActions result = performStockRequest(createUserToken(), VALID_ADD_REQUEST);

        assertErrorResponse(
                result,
                HttpStatus.FORBIDDEN,
                "FORBIDDEN",
                "접근 권한이 없습니다."
        );

        verifyNoInteractions(adminBookStockService);
    }

    // 10. 없는 교재에 재고 추가
    @Test
    @DisplayName("없는 교재에 재고 추가 / 404 BOOK_NOT_FOUND 반환")
    void returnsNotFoundForMissingBook() throws Exception {

        // given
        when(adminBookStockService.addStock(21L, 5))
                .thenThrow(new CustomException(ErrorCode.BOOK_NOT_FOUND));

        // when
        ResultActions result = performStockRequest(createAdminToken(), VALID_ADD_REQUEST);

        // then
        assertErrorResponse(
                result,
                HttpStatus.NOT_FOUND,
                "BOOK_NOT_FOUND",
                "교재를 찾을 수 없습니다."
        );
    }

    // 11. 동시 수정 충돌
    @Test
    @DisplayName("동시 수정 충돌 / 409 CONCURRENT_UPDATE 반환")
    void returnsConflictOnConcurrentUpdate() throws Exception {

        // given
        when(adminBookStockService.addStock(21L, 5))
                .thenThrow(new ObjectOptimisticLockingFailureException(Book.class, 21L));

        // when
        ResultActions result = performStockRequest(createAdminToken(), VALID_ADD_REQUEST);

        // then
        assertErrorResponse(
                result,
                HttpStatus.CONFLICT,
                "CONCURRENT_UPDATE",
                "다른 요청과 동시에 수정되어 처리하지 못했습니다. 다시 시도해 주세요."
        );
    }

    // 12. 정상 재고 수정
    @Test
    @DisplayName("관리자가 재고를 수정 (양수) / 200, 변경된 재고 반환")
    void updateStockSuccessfully() throws Exception {

        // given
        when(adminBookStockService.updateStock(21L, 5))
                .thenReturn(new BookStockAddResponse(21L, 5, Book.Status.ON_SALE));

        // when
        ResultActions result = performUpdateStockRequest(createAdminToken(), """
                { "stockQuantity": 5 }
                """);

        // then
        result.andExpect(status().isOk())
              .andExpect(jsonPath("$.success").value(true))
              .andExpect(jsonPath("$.data.stockQuantity").value(5))
              .andExpect(jsonPath("$.data.status").value("ON_SALE"));

        verify(adminBookStockService).updateStock(21L, 5);
    }

    // 13. 정상 재고 수정 (0)
    @Test
    @DisplayName("관리자가 재고를 수정 (0) / 200, 변경된 재고 반환")
    void updateZeroStockSuccessfully() throws Exception {

        // given
        when(adminBookStockService.updateStock(21L, 0))
                .thenReturn(new BookStockAddResponse(21L, 0, Book.Status.SOLD_OUT));

        // when
        ResultActions result = performUpdateStockRequest(createAdminToken(), """
                { "stockQuantity": 0 }
                """);

        // then
        result.andExpect(status().isOk())
              .andExpect(jsonPath("$.success").value(true))
              .andExpect(jsonPath("$.data.bookId").value(21))
              .andExpect(jsonPath("$.data.stockQuantity").value(0))
              .andExpect(jsonPath("$.data.status").value("SOLD_OUT"));

        verify(adminBookStockService).updateStock(21L, 0);
    }


    // 14. 비정상 재고 수정 (음수)
    @Test
    @DisplayName("비정상 재고 수정 (음수) / 400 INVALID_INPUT 반환")
    void updateNegativeStock() throws Exception {

        // when
        ResultActions result = performUpdateStockRequest(createAdminToken(), """
                { "stockQuantity": -1 }
                """);

        // then
        assertErrorResponse(
                result,
                HttpStatus.BAD_REQUEST,
                "INVALID_INPUT",
                "stockQuantity: 재고는 음수가 될 수 없습니다."
        );

        verifyNoInteractions(adminBookStockService);
    }

    // 15. 수정할 재고에 값을 넣지 않음
    @Test
    @DisplayName("수정 수량 누락 / 400 INVALID_INPUT 반환")
    void rejectsMissingQuantityOnUpdate() throws Exception {

        // when
        ResultActions result = performUpdateStockRequest(createAdminToken(), """
                { }
                """);

        // then
        assertErrorResponse(
                result,
                HttpStatus.BAD_REQUEST,
                "INVALID_INPUT",
                "stockQuantity: 변경할 수량은 필수입니다."
        );

        verifyNoInteractions(adminBookStockService);
    }

    // 16. 비로그인 수정 접근
    @Test
    @DisplayName("토큰 없이 교재 재고 수정 / 401 UNAUTHORIZED 반환")
    void rejectsUnauthenticatedRequestOnUpdate() throws Exception {

        ResultActions result = mockMvc.perform(
                put(STOCK_URL)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_UPDATE_REQUEST)
        );
        assertErrorResponse(
                result,
                HttpStatus.UNAUTHORIZED,
                "UNAUTHORIZED",
                "로그인이 필요합니다.");

        verifyNoInteractions(adminBookStockService);
    }

    // 17. 일반 회원 수정 접근
    @Test
    @DisplayName("일반 회원이 교재 재고 수정 / 403 FORBIDDEN 반환")
    void rejectsUserRequestOnUpdate() throws Exception {

        ResultActions result = performUpdateStockRequest(createUserToken(), VALID_UPDATE_REQUEST);

        assertErrorResponse(
                result,
                HttpStatus.FORBIDDEN,
                "FORBIDDEN",
                "접근 권한이 없습니다."
        );

        verifyNoInteractions(adminBookStockService);
    }



}