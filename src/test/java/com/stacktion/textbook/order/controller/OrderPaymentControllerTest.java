package com.stacktion.textbook.order.controller;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stacktion.textbook.global.security.JwtTokenProvider;
import com.stacktion.textbook.order.service.OrderPaymentService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 모의 결제 API 요청 검증 테스트
 * 결제 금액이 0원·음수·없음이면 서비스까지 가지 않고 400 (INVALID_INPUT)
 */
@SpringBootTest
@AutoConfigureMockMvc
class OrderPaymentControllerTest {

    private static final Long MEMBER_ID = 1L;
    private static final Long ORDER_ID = 10L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private OrderPaymentService orderPaymentService;

    private ResultActions pay(String body) throws Exception {
        String token = jwtTokenProvider.createToken(MEMBER_ID, "user@test.com", "USER");
        return mockMvc.perform(post("/api/orders/{orderId}/payment", ORDER_ID)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    @ParameterizedTest(name = "[{index}] amount={0} → 400")
    @ValueSource(ints = {0, -1, -30000})
    @DisplayName("결제 금액이 0원·음수면 400 INVALID_INPUT, 서비스는 부르지 않는다")
    void pay_zeroOrNegativeAmount_badRequest(int amount) throws Exception {
        pay("{\"amount\": " + amount + "}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.message").value("amount: 결제 금액은 0보다 커야 합니다."));

        verify(orderPaymentService, never()).payOrder(anyLong(), anyLong(), anyInt());
    }

    @Test
    @DisplayName("결제 금액이 없으면 400 INVALID_INPUT, 서비스는 부르지 않는다")
    void pay_missingAmount_badRequest() throws Exception {
        pay("{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.message").value("amount: 결제 금액은 필수입니다."));

        verify(orderPaymentService, never()).payOrder(anyLong(), anyLong(), anyInt());
    }
}
