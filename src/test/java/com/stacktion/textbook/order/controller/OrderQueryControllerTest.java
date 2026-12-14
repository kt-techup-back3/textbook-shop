package com.stacktion.textbook.order.controller;

import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.global.security.JwtTokenProvider;
import com.stacktion.textbook.order.dto.OrderDetailResponse;
import com.stacktion.textbook.order.dto.OrderPageResponse;
import com.stacktion.textbook.order.dto.OrderSummaryResponse;
import com.stacktion.textbook.order.service.OrderQueryService;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.nullValue;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class OrderQueryControllerTest {

    private static final String ORDER_URL = "/api/orders";

    private static final Long MEMBER_ID = 1L;
    private static final Long ADMIN_ID = 2L;
    private static final Long ORDER_ID = 10L;
    private static final Long BOOK_ID = 21L;
    private static final Long ORDER_ITEM_ID = 31L;

    private static final LocalDateTime CREATED_AT =
            LocalDateTime.of(2026, 12, 10, 10, 30);

    private static final String CREATED_AT_JSON =
            "2026-12-10T10:30:00";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private OrderQueryService orderQueryService;

    private String createUserToken() {
        return jwtTokenProvider.createToken(
                MEMBER_ID,
                "user@test.com",
                "USER"
        );
    }

    private String createAdminToken() {
        return jwtTokenProvider.createToken(
                ADMIN_ID,
                "admin@stacktion.com",
                "ADMIN"
        );
    }

    private OrderSummaryResponse createSummaryResponse() {
        return new OrderSummaryResponse(
                ORDER_ID,
                "PAID",
                64000,
                CREATED_AT
        );
    }

    private OrderPageResponse createPageResponse(
            int page,
            int size
    ) {
        return new OrderPageResponse(
                List.of(createSummaryResponse()),
                page,
                size,
                1L,
                1
        );
    }

    private OrderDetailResponse createDetailResponse() {
        return new OrderDetailResponse(
                ORDER_ID,
                "PAID",
                64000,
                CREATED_AT,
                List.of(
                        new OrderDetailResponse.Item(
                                ORDER_ITEM_ID,
                                BOOK_ID,
                                "Spring Boot 실전 입문",
                                2,
                                32000
                        )
                )
        );
    }

    private ResultActions performAuthenticatedGet(
            String url,
            String token
    ) throws Exception {

        return mockMvc.perform(
                get(url)
                        .header(
                                "Authorization",
                                "Bearer " + token
                        )
        );
    }

    private void expectError(
            ResultActions result,
            ErrorCode errorCode
    ) throws Exception {

        result
                .andExpect(status().is(
                        errorCode.getStatus().value()
                ))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data.code")
                        .value(errorCode.name()))
                .andExpect(jsonPath("$.message")
                        .value(errorCode.getMessage()));
    }

    // ==================================================
    // 주문 목록 조회
    // ==================================================

    // 01. 기본 페이징 및 정상 응답
    @Test
    @DisplayName("주문 목록을 기본 페이징 조건으로 조회한다")
    void getsOrdersWithDefaultPagination() throws Exception {
        when(orderQueryService.getOrders(
                MEMBER_ID, 0, 10
        )).thenReturn(createPageResponse(0, 10));

        performAuthenticatedGet(
                ORDER_URL,
                createUserToken()
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message")
                        .value(nullValue()))
                .andExpect(jsonPath("$.data.content.length()")
                        .value(1))
                .andExpect(jsonPath("$.data.content[0].orderId")
                        .value(ORDER_ID.intValue()))
                .andExpect(jsonPath("$.data.content[0].status")
                        .value("PAID"))
                .andExpect(jsonPath("$.data.content[0].totalPrice")
                        .value(64000))
                .andExpect(jsonPath("$.data.content[0].createdAt")
                        .isString())
                .andExpect(jsonPath("$.data.content[0].createdAt")
                        .value(CREATED_AT_JSON))
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.size").value(10))
                .andExpect(jsonPath("$.data.totalElements")
                        .value(1))
                .andExpect(jsonPath("$.data.totalPages")
                        .value(1));

        verify(orderQueryService).getOrders(
                MEMBER_ID, 0, 10
        );
    }

    // 02. 지정된 페이징 조건
    @Test
    @DisplayName("지정한 페이지 번호와 크기를 Service에 전달한다")
    void passesCustomPagination() throws Exception {
        when(orderQueryService.getOrders(
                MEMBER_ID, 2, 20
        )).thenReturn(
                new OrderPageResponse(
                        List.of(createSummaryResponse()),
                        2,
                        20,
                        41L,
                        3
                )
        );

        mockMvc.perform(
                get(ORDER_URL)
                        .param("page", "2")
                        .param("size", "20")
                        .header(
                                "Authorization",
                                "Bearer " + createUserToken()
                        )
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.page").value(2))
                .andExpect(jsonPath("$.data.size").value(20))
                .andExpect(jsonPath("$.data.totalElements")
                        .value(41))
                .andExpect(jsonPath("$.data.totalPages")
                        .value(3));

        verify(orderQueryService).getOrders(
                MEMBER_ID, 2, 20
        );
    }

    // 03. 빈 주문 목록
    @Test
    @DisplayName("주문 내역이 없으면 200과 빈 목록을 반환한다")
    void returnsEmptyOrderList() throws Exception {
        when(orderQueryService.getOrders(
                MEMBER_ID, 0, 10
        )).thenReturn(
                new OrderPageResponse(
                        List.of(),
                        0,
                        10,
                        0L,
                        0
                )
        );

        performAuthenticatedGet(
                ORDER_URL,
                createUserToken()
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.data.content").isEmpty())
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.size").value(10))
                .andExpect(jsonPath("$.data.totalElements")
                        .value(0))
                .andExpect(jsonPath("$.data.totalPages")
                        .value(0));
    }

    // 04. 조회 범위를 벗어난 페이지
    @Test
    @DisplayName("범위 밖 페이지는 200과 빈 목록을 반환한다")
    void returnsOutOfRangePage() throws Exception {
        when(orderQueryService.getOrders(
                MEMBER_ID, 5, 10
        )).thenReturn(
                new OrderPageResponse(
                        List.of(),
                        5,
                        10,
                        21L,
                        3
                )
        );

        mockMvc.perform(
                get(ORDER_URL)
                        .param("page", "5")
                        .param("size", "10")
                        .header(
                                "Authorization",
                                "Bearer " + createUserToken()
                        )
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isEmpty())
                .andExpect(jsonPath("$.data.page").value(5))
                .andExpect(jsonPath("$.data.size").value(10))
                .andExpect(jsonPath("$.data.totalElements")
                        .value(21))
                .andExpect(jsonPath("$.data.totalPages")
                        .value(3));

        verify(orderQueryService).getOrders(
                MEMBER_ID, 5, 10
        );
    }

    // 05~06. 페이지 크기 경계
    @ParameterizedTest
    @ValueSource(ints = {1, 100})
    @DisplayName("허용되는 페이지 크기 경계를 Service에 전달한다")
    void acceptsPageSizeBoundaries(int size) throws Exception {
        when(orderQueryService.getOrders(
                MEMBER_ID, 0, size
        )).thenReturn(createPageResponse(0, size));

        mockMvc.perform(
                get(ORDER_URL)
                        .param("size", String.valueOf(size))
                        .header(
                                "Authorization",
                                "Bearer " + createUserToken()
                        )
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.size").value(size));

        verify(orderQueryService).getOrders(
                MEMBER_ID, 0, size
        );
    }

    // 07~10. 잘못된 페이징 값 및 오프셋
    @ParameterizedTest
    @CsvSource({
            "-1, 10",
            "0, 0",
            "0, 101",
            "21474837, 100"
    })
    @DisplayName("잘못된 페이징 값의 Service 예외를 400으로 반환한다")
    void returnsBadRequestForInvalidPagination(
            int page,
            int size
    ) throws Exception {

        when(orderQueryService.getOrders(
                MEMBER_ID, page, size
        )).thenThrow(
                new CustomException(ErrorCode.INVALID_INPUT)
        );

        ResultActions result = mockMvc.perform(
                get(ORDER_URL)
                        .param("page", String.valueOf(page))
                        .param("size", String.valueOf(size))
                        .header(
                                "Authorization",
                                "Bearer " + createUserToken()
                        )
        );

        expectError(result, ErrorCode.INVALID_INPUT);

        verify(orderQueryService).getOrders(
                MEMBER_ID, page, size
        );
    }

    // 11~14. 페이징 파라미터 타입 오류
    @ParameterizedTest
    @CsvSource({
            "page, abc",
            "size, abc",
            "page, 2147483648",
            "size, 2147483648"
    })
    @DisplayName("페이징 타입 오류는 Service 호출 전에 400으로 처리한다")
    void rejectsInvalidPaginationType(
            String parameter,
            String value
    ) throws Exception {

        ResultActions result = mockMvc.perform(
                get(ORDER_URL)
                        .param(parameter, value)
                        .header(
                                "Authorization",
                                "Bearer " + createUserToken()
                        )
        );

        expectError(result, ErrorCode.INVALID_INPUT);

        verifyNoInteractions(orderQueryService);
    }

    // 15. 관리자 본인 주문 목록
    @Test
    @DisplayName("관리자도 본인의 회원 ID로 주문 목록을 조회한다")
    void getsAdminOwnOrders() throws Exception {
        when(orderQueryService.getOrders(
                ADMIN_ID, 0, 10
        )).thenReturn(createPageResponse(0, 10));

        performAuthenticatedGet(
                ORDER_URL,
                createAdminToken()
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content.length()")
                        .value(1));

        verify(orderQueryService).getOrders(
                ADMIN_ID, 0, 10
        );
    }

    // ==================================================
    // 주문 상세 조회
    // ==================================================

    // 16. 정상 주문 상세 조회
    @Test
    @DisplayName("본인 주문 상세와 주문 상품 정보를 반환한다")
    void getsOrderDetailSuccessfully() throws Exception {
        when(orderQueryService.getOrder(
                MEMBER_ID, ORDER_ID
        )).thenReturn(createDetailResponse());

        performAuthenticatedGet(
                ORDER_URL + "/" + ORDER_ID,
                createUserToken()
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message")
                        .value(nullValue()))
                .andExpect(jsonPath("$.data.orderId")
                        .value(ORDER_ID.intValue()))
                .andExpect(jsonPath("$.data.status")
                        .value("PAID"))
                .andExpect(jsonPath("$.data.totalPrice")
                        .value(64000))
                .andExpect(jsonPath("$.data.createdAt")
                        .isString())
                .andExpect(jsonPath("$.data.createdAt")
                        .value(CREATED_AT_JSON))
                .andExpect(jsonPath("$.data.items.length()")
                        .value(1))
                .andExpect(jsonPath("$.data.items[0].orderItemId")
                        .value(ORDER_ITEM_ID.intValue()))
                .andExpect(jsonPath("$.data.items[0].bookId")
                        .value(BOOK_ID.intValue()))
                .andExpect(jsonPath("$.data.items[0].title")
                        .value("Spring Boot 실전 입문"))
                .andExpect(jsonPath("$.data.items[0].quantity")
                        .value(2))
                .andExpect(jsonPath("$.data.items[0].orderPrice")
                        .value(32000));

        verify(orderQueryService).getOrder(
                MEMBER_ID, ORDER_ID
        );
    }

    // 17~18. 잘못된 주문 ID
    @ParameterizedTest
    @ValueSource(longs = {0L, -1L})
    @DisplayName("잘못된 주문 ID의 Service 예외를 400으로 반환한다")
    void returnsBadRequestForInvalidOrderId(
            long orderId
    ) throws Exception {

        when(orderQueryService.getOrder(
                MEMBER_ID, orderId
        )).thenThrow(
                new CustomException(ErrorCode.INVALID_INPUT)
        );

        ResultActions result = performAuthenticatedGet(
                ORDER_URL + "/" + orderId,
                createUserToken()
        );

        expectError(result, ErrorCode.INVALID_INPUT);

        verify(orderQueryService).getOrder(
                MEMBER_ID, orderId
        );
    }

    // 19~20. 주문 ID 타입 오류
    @ParameterizedTest
    @ValueSource(strings = {
            "abc",
            "9223372036854775808"
    })
    @DisplayName("주문 ID 타입 오류는 Service 호출 전에 400으로 처리한다")
    void rejectsInvalidOrderIdType(
            String orderId
    ) throws Exception {

        ResultActions result = performAuthenticatedGet(
                ORDER_URL + "/" + orderId,
                createUserToken()
        );

        expectError(result, ErrorCode.INVALID_INPUT);

        verifyNoInteractions(orderQueryService);
    }

    // 21. 존재하지 않는 주문
    @Test
    @DisplayName("존재하지 않는 주문은 404 ORDER_NOT_FOUND를 반환한다")
    void returnsNotFoundForMissingOrder() throws Exception {
        when(orderQueryService.getOrder(
                MEMBER_ID, ORDER_ID
        )).thenThrow(
                new CustomException(ErrorCode.ORDER_NOT_FOUND)
        );

        ResultActions result = performAuthenticatedGet(
                ORDER_URL + "/" + ORDER_ID,
                createUserToken()
        );

        expectError(result, ErrorCode.ORDER_NOT_FOUND);

        verify(orderQueryService).getOrder(
                MEMBER_ID, ORDER_ID
        );
    }

    // 22. 일반 회원의 타인 주문 조회
    @Test
    @DisplayName("다른 회원의 주문 조회는 403 FORBIDDEN을 반환한다")
    void returnsForbiddenForOtherMembersOrder()
            throws Exception {

        when(orderQueryService.getOrder(
                MEMBER_ID, ORDER_ID
        )).thenThrow(
                new CustomException(ErrorCode.FORBIDDEN)
        );

        ResultActions result = performAuthenticatedGet(
                ORDER_URL + "/" + ORDER_ID,
                createUserToken()
        );

        expectError(result, ErrorCode.FORBIDDEN);

        verify(orderQueryService).getOrder(
                MEMBER_ID, ORDER_ID
        );
    }

    // 23. 관리자 본인 주문 상세 조회
    @Test
    @DisplayName("관리자는 본인의 주문 상세를 조회할 수 있다")
    void getsAdminOwnOrderDetail() throws Exception {
        when(orderQueryService.getOrder(
                ADMIN_ID, ORDER_ID
        )).thenReturn(createDetailResponse());

        performAuthenticatedGet(
                ORDER_URL + "/" + ORDER_ID,
                createAdminToken()
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.orderId")
                        .value(ORDER_ID.intValue()));

        verify(orderQueryService).getOrder(
                ADMIN_ID, ORDER_ID
        );
    }

    // 24. 관리자 타인 주문 조회
    @Test
    @DisplayName("관리자의 타인 주문 조회도 403 FORBIDDEN을 반환한다")
    void returnsForbiddenForAdminAccessingOthersOrder()
            throws Exception {

        when(orderQueryService.getOrder(
                ADMIN_ID, ORDER_ID
        )).thenThrow(
                new CustomException(ErrorCode.FORBIDDEN)
        );

        ResultActions result = performAuthenticatedGet(
                ORDER_URL + "/" + ORDER_ID,
                createAdminToken()
        );

        expectError(result, ErrorCode.FORBIDDEN);

        verify(orderQueryService).getOrder(
                ADMIN_ID, ORDER_ID
        );
    }

    // ==================================================
    // JWT 인증 및 접근 제어
    // ==================================================

    // 25~26. 인증 토큰 없음
    @ParameterizedTest
    @ValueSource(strings = {
            "/api/orders",
            "/api/orders/10"
    })
    @DisplayName("인증 토큰이 없으면 주문 조회를 거부한다")
    void rejectsRequestsWithoutToken(
            String url
    ) throws Exception {

        ResultActions result = mockMvc.perform(get(url));

        expectError(result, ErrorCode.UNAUTHORIZED);

        verifyNoInteractions(orderQueryService);
    }

    // 27~28. 유효하지 않은 JWT
    @ParameterizedTest
    @ValueSource(strings = {
            "/api/orders",
            "/api/orders/10"
    })
    @DisplayName("유효하지 않은 JWT는 401로 처리한다")
    void rejectsInvalidJwt(
            String url
    ) throws Exception {

        ResultActions result = mockMvc.perform(
                get(url)
                        .header(
                                "Authorization",
                                "Bearer invalid-token"
                        )
        );

        expectError(result, ErrorCode.UNAUTHORIZED);

        verifyNoInteractions(orderQueryService);
    }

    // 29~30. Bearer 접두사 누락
    @ParameterizedTest
    @ValueSource(strings = {
            "/api/orders",
            "/api/orders/10"
    })
    @DisplayName("Bearer 접두사가 없으면 인증을 거부한다")
    void rejectsTokenWithoutBearerPrefix(
            String url
    ) throws Exception {

        ResultActions result = mockMvc.perform(
                get(url)
                        .header(
                                "Authorization",
                                createUserToken()
                        )
        );

        expectError(result, ErrorCode.UNAUTHORIZED);

        verifyNoInteractions(orderQueryService);
    }
}
