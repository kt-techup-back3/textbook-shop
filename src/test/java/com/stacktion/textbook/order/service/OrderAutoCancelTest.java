package com.stacktion.textbook.order.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.cart.repository.CartItemRepository;
import com.stacktion.textbook.cart.repository.CartRepository;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.member.repository.MemberRepository;
import com.stacktion.textbook.order.dto.OrderCreateRequest;
import com.stacktion.textbook.order.dto.OrderItemRequest;
import com.stacktion.textbook.order.entity.Order;
import com.stacktion.textbook.order.entity.OrderStatus;
import com.stacktion.textbook.order.repository.OrderRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 결제대기 주문 자동 취소 확인
 *  - 15분이 지난 결제대기 주문만 취소하고 재고를 되돌리는지
 *  - 결제와 자동 취소가 동시에 겹쳐도 둘 중 하나만 성공하는지
 *
 * 15분을 실제로 기다리지 않고, 주문 시각을 과거로 바꿔서 확인해요.
 * ⚠️ @Transactional 을 붙이지 않아요. 스레드마다 각자 트랜잭션으로 DB에 접근해야 락이 시험돼요.
 */
@SpringBootTest(properties = {"spring.jpa.show-sql=false",
        "app.order.auto-cancel-enabled=false", "app.order.auto-cancel-minutes=15"})
class OrderAutoCancelTest {

    private static final int FIRST_STOCK = 10;
    private static final int ORDER_QUANTITY = 3;
    private static final int TOTAL_PRICE = 30000;

    @Autowired
    private OrderAutoCancelService orderAutoCancelService;

    @Autowired
    private OrderPaymentService orderPaymentService;

    @Autowired
    private OrderService orderService;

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

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Long memberId;
    private Long bookId;
    private Long orderId;

    /** 재고 10권 교재를 3권 주문해 둔다 (재고 7, 결제대기) */
    @BeforeEach
    void setUp() {
        Member member = memberRepository.save(Member.builder()
                .email("auto-cancel@test.com")
                .password("pw")
                .name("자동취소")
                .build());
        memberId = member.getId();

        Book book = bookRepository.save(new Book("자동 취소 교재", "저자", "출판사", null,
                "IT", "설명", 10000, FIRST_STOCK, null, null));
        bookId = book.getId();

        orderId = orderService.createOrder(memberId,
                new OrderCreateRequest(List.of(new OrderItemRequest(bookId, ORDER_QUANTITY)))).orderId();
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
    @DisplayName("15분이 지난 결제대기 주문은 취소되고, 재고와 취소 사유가 맞게 남는다")
    void cancelsExpiredOrder() {
        makeOrderOld(16);

        int cancelled = orderAutoCancelService.cancelExpiredOrders();

        assertThat(cancelled).isGreaterThanOrEqualTo(1);
        assertThat(findOrder().getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(findOrder().getCancelReason()).isEqualTo(OrderPaymentService.AUTO_CANCEL_REASON);
        assertThat(findStock()).isEqualTo(FIRST_STOCK);
    }

    @Test
    @DisplayName("아직 15분이 안 지난 주문은 그대로 결제대기다")
    void keepsRecentOrder() {
        makeOrderOld(13);

        orderAutoCancelService.cancelExpiredOrders();

        assertThat(findOrder().getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(findStock()).isEqualTo(FIRST_STOCK - ORDER_QUANTITY);
    }

    @Test
    @DisplayName("이미 결제한 주문은 15분이 지나도 취소되지 않는다")
    void keepsPaidOrder() {
        orderPaymentService.payOrder(memberId, orderId, TOTAL_PRICE);
        makeOrderOld(16);

        orderAutoCancelService.cancelExpiredOrders();
        boolean cancelled = orderPaymentService.cancelIfPaymentExpired(orderId, LocalDateTime.now());

        assertThat(cancelled).isFalse();
        assertThat(findOrder().getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(findStock()).isEqualTo(FIRST_STOCK - ORDER_QUANTITY);
    }

    @Test
    @DisplayName("자동 취소가 10번 동시에 실행돼도 1번만 취소되고 재고는 한 번만 되돌아온다")
    void cancelsOnlyOnce() throws Exception {
        makeOrderOld(16);
        LocalDateTime deadline = LocalDateTime.now().minusMinutes(15);
        ExecutorService executor = Executors.newFixedThreadPool(10);
        CountDownLatch start = new CountDownLatch(1);

        try {
            List<Future<Boolean>> results = new ArrayList<>();
            for (int i = 0; i < 10; i++) {
                results.add(executor.submit(() -> {
                    start.await();
                    return orderPaymentService.cancelIfPaymentExpired(orderId, deadline);
                }));
            }
            start.countDown();

            int success = 0;
            for (Future<Boolean> result : results) {
                if (result.get(30, TimeUnit.SECONDS)) {
                    success++;
                }
            }
            assertThat(success).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }

        assertThat(findOrder().getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(findStock()).isEqualTo(FIRST_STOCK);
    }

    @RepeatedTest(10)
    @DisplayName("결제와 자동 취소가 동시에 겹치면 둘 중 하나만 성공하고 재고도 맞는다")
    void payAndAutoCancelAtTheSameTime() throws Exception {
        makeOrderOld(16);
        LocalDateTime deadline = LocalDateTime.now().minusMinutes(15);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);

        boolean paid;
        boolean cancelled;
        try {
            Future<Boolean> payResult = executor.submit(() -> {
                start.await();
                return tryPay();
            });
            Future<Boolean> cancelResult = executor.submit(() -> {
                start.await();
                return orderPaymentService.cancelIfPaymentExpired(orderId, deadline);
            });
            start.countDown();

            paid = payResult.get(30, TimeUnit.SECONDS);
            cancelled = cancelResult.get(30, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }

        // 둘 다 성공하거나 둘 다 실패하면 안 돼요
        assertThat(paid).isNotEqualTo(cancelled);
        assertThat(findOrder().getStatus()).isEqualTo(paid ? OrderStatus.PAID : OrderStatus.CANCELLED);
        assertThat(findStock()).isEqualTo(paid ? FIRST_STOCK - ORDER_QUANTITY : FIRST_STOCK);
    }

    /** 결제 성공이면 true, 이미 취소돼서 막히면 false (그 밖의 에러는 테스트 실패) */
    private boolean tryPay() {
        try {
            orderPaymentService.payOrder(memberId, orderId, TOTAL_PRICE);
            return true;
        } catch (CustomException e) {
            assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_ORDER_STATUS);
            return false;
        }
    }

    /** 주문 시각을 minutes분 전으로 바꾸기 */
    private void makeOrderOld(int minutes) {
        jdbcTemplate.update("update orders set created_at = ? where order_id = ?",
                LocalDateTime.now().minusMinutes(minutes), orderId);
    }

    private Order findOrder() {
        return orderRepository.findById(orderId).orElseThrow();
    }

    private int findStock() {
        return bookRepository.findById(bookId).orElseThrow().getStockQuantity();
    }
}
