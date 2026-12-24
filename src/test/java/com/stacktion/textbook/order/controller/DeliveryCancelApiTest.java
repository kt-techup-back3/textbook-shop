package com.stacktion.textbook.order.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.cart.repository.CartItemRepository;
import com.stacktion.textbook.cart.repository.CartRepository;
import com.stacktion.textbook.global.security.JwtTokenProvider;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.member.repository.MemberRepository;
import com.stacktion.textbook.order.dto.OrderCreateRequest;
import com.stacktion.textbook.order.dto.OrderItemRequest;
import com.stacktion.textbook.order.entity.OrderStatus;
import com.stacktion.textbook.order.repository.OrderRepository;
import com.stacktion.textbook.order.service.OrderPaymentService;
import com.stacktion.textbook.order.service.OrderService;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 배송과 주문 취소 API 테스트: 배송이 시작되면 회원이 주문을 취소할 수 없는지 확인해요.
 * 로그인 토큰 검사부터 DB 저장까지 실제 API 흐름 그대로 확인해요.
 */
@SpringBootTest
@AutoConfigureMockMvc
class DeliveryCancelApiTest {

    private static final int FIRST_STOCK = 10;
    private static final int ORDER_QUANTITY = 2;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderPaymentService orderPaymentService;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private CartItemRepository cartItemRepository;

    private Long memberId;
    private Long bookId;
    private Long orderId;
    private String userToken;
    private String adminToken;

    /** 재고 10권 교재를 2권 주문하고 결제까지 끝낸 상태 (배송 대기) */
    @BeforeEach
    void setUp() {
        String email = "delivery-cancel@test.com";
        memberId = memberRepository.save(Member.builder()
                .email(email)
                .password("pw")
                .name("배송취소")
                .build()).getId();
        bookId = bookRepository.save(new Book("배송 취소 교재", "저자", "출판사", null,
                "IT", "설명", 10000, FIRST_STOCK, null, null)).getId();
        orderId = orderService.createOrder(memberId,
                new OrderCreateRequest(List.of(new OrderItemRequest(bookId, ORDER_QUANTITY)))).orderId();
        orderPaymentService.payOrder(memberId, orderId, 20000);

        userToken = jwtTokenProvider.createToken(memberId, email, "USER");
        adminToken = jwtTokenProvider.createToken(memberId, email, "ADMIN");
    }

    @AfterEach
    void cleanUp() {
        cartRepository.findByMemberId(memberId).ifPresent(cart -> {
            cartItemRepository.deleteAll(cartItemRepository.findAllByCartId(cart.getId()));
            cartRepository.delete(cart);
        });
        orderRepository.deleteById(orderId);
        bookRepository.deleteById(bookId);
        memberRepository.deleteById(memberId);
    }

    @Test
    @DisplayName("배송 중인 주문을 취소하면 409, 주문과 재고는 그대로")
    void cancelWhileShipping_409() throws Exception {
        call(adminToken, "/api/admin/orders/" + orderId + "/delivery/start").andExpect(status().isOk());

        call(userToken, "/api/orders/" + orderId + "/cancel")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.data.code").value("INVALID_ORDER_STATUS"));

        assertOrder(OrderStatus.PAID, FIRST_STOCK - ORDER_QUANTITY);
    }

    @Test
    @DisplayName("배송 완료된 주문을 취소하면 409, 주문과 재고는 그대로")
    void cancelAfterDelivered_409() throws Exception {
        call(adminToken, "/api/admin/orders/" + orderId + "/delivery/start").andExpect(status().isOk());
        call(adminToken, "/api/admin/orders/" + orderId + "/delivery/complete").andExpect(status().isOk());

        call(userToken, "/api/orders/" + orderId + "/cancel")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.data.code").value("INVALID_ORDER_STATUS"));

        assertOrder(OrderStatus.PAID, FIRST_STOCK - ORDER_QUANTITY);
    }

    @Test
    @DisplayName("(기준) 배송 대기 중이면 취소되고 재고가 돌아온다")
    void cancelBeforeShipping_200() throws Exception {
        call(userToken, "/api/orders/" + orderId + "/cancel").andExpect(status().isOk());

        assertOrder(OrderStatus.CANCELLED, FIRST_STOCK);
    }

    @Test
    @DisplayName("일반 회원이 배송을 시작하면 403, 여전히 취소할 수 있다")
    void userStartsDelivery_403() throws Exception {
        call(userToken, "/api/admin/orders/" + orderId + "/delivery/start")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.data.code").value("FORBIDDEN"));

        call(userToken, "/api/orders/" + orderId + "/cancel").andExpect(status().isOk());
    }

    private ResultActions call(String token, String url) throws Exception {
        return mockMvc.perform(post(url).header("Authorization", "Bearer " + token));
    }

    private void assertOrder(OrderStatus expectedStatus, int expectedStock) {
        assertThat(orderRepository.findById(orderId).orElseThrow().getStatus()).isEqualTo(expectedStatus);
        assertThat(bookRepository.findById(bookId).orElseThrow().getStockQuantity()).isEqualTo(expectedStock);
    }
}
