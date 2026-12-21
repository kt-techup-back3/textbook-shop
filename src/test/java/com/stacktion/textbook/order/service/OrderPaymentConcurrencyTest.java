package com.stacktion.textbook.order.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.cart.entity.CartItem;
import com.stacktion.textbook.cart.repository.CartItemRepository;
import com.stacktion.textbook.cart.repository.CartRepository;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.member.repository.MemberRepository;
import com.stacktion.textbook.order.dto.OrderCreateRequest;
import com.stacktion.textbook.order.dto.OrderItemRequest;
import com.stacktion.textbook.order.entity.OrderStatus;
import com.stacktion.textbook.order.repository.OrderRepository;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 같은 주문에 결제·취소 요청이 "동시에" 여러 번 와도 한 번만 처리되는지 확인합니다.
 * (더블클릭, 네트워크 재전송 같은 상황)
 *
 * ⚠️ @Transactional 을 붙이지 않아요. 스레드마다 각자 트랜잭션으로 DB에 접근해야 락이 시험돼요.
 */
@SpringBootTest(properties = "spring.jpa.show-sql=false")
class OrderPaymentConcurrencyTest {

    private static final int REQUEST_COUNT = 10;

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

    private Long memberId;
    private Long bookId;
    private Long orderId;

    /** 재고 10권 교재를 3권 주문해 둔다 (재고 7, 결제대기) */
    @BeforeEach
    void setUp() {
        Member member = memberRepository.save(Member.builder()
                .email("pay-concurrency@test.com")
                .password("pw")
                .name("동시요청")
                .build());
        memberId = member.getId();

        Book book = bookRepository.save(new Book("동시 결제 교재", "저자", "출판사", null,
                "IT", "설명", 10000, 10, null, null));
        bookId = book.getId();

        orderId = orderService.createOrder(memberId,
                new OrderCreateRequest(List.of(new OrderItemRequest(bookId, 3)))).orderId();
    }

    @AfterEach
    void cleanUp() {
        // 이 테스트에서 만든 데이터만 지운다 (취소 후 장바구니에 다시 담긴 항목 포함)
        cartRepository.findByMemberId(memberId).ifPresent(cart -> {
            cartItemRepository.deleteAll(cartItemRepository.findAllByCartId(cart.getId()));
            cartRepository.delete(cart);
        });
        orderRepository.deleteById(orderId);
        bookRepository.deleteById(bookId);
        memberRepository.deleteById(memberId);
    }

    /** 결과 집계: 성공 / 상태 때문에 막힘 / 그 밖의 에러 */
    record Result(int success, int blocked, int otherError) {
    }

    interface Action {
        void run() throws Exception;
    }

    /** 같은 요청을 REQUEST_COUNT 번 동시에 보낸다 */
    private Result sendAtTheSameTime(Action action) throws InterruptedException {
        ExecutorService executor = Executors.newFixedThreadPool(REQUEST_COUNT);
        CountDownLatch ready = new CountDownLatch(1);              // 출발 신호
        CountDownLatch done = new CountDownLatch(REQUEST_COUNT);   // 다 끝났는지

        AtomicInteger success = new AtomicInteger();
        AtomicInteger blocked = new AtomicInteger();
        AtomicInteger otherError = new AtomicInteger();

        for (int i = 0; i < REQUEST_COUNT; i++) {
            executor.submit(() -> {
                try {
                    ready.await();
                    action.run();
                    success.incrementAndGet();
                } catch (CustomException e) {
                    if (e.getErrorCode() == ErrorCode.INVALID_ORDER_STATUS) {
                        blocked.incrementAndGet();
                    } else {
                        otherError.incrementAndGet();
                    }
                } catch (Exception e) {
                    System.out.println("[동시요청-에러] " + e.getClass().getName() + " : " + e.getMessage());
                    otherError.incrementAndGet();
                } finally {
                    done.countDown();
                }
            });
        }

        ready.countDown();   // 다 같이 출발!
        done.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        return new Result(success.get(), blocked.get(), otherError.get());
    }

    @Test
    @DisplayName("같은 주문을 10번 동시에 취소해도 1번만 성공하고 재고는 한 번만 복구된다")
    void cancelAtTheSameTime() throws InterruptedException {
        Result result = sendAtTheSameTime(() -> orderPaymentService.cancelOrder(memberId, orderId));

        assertThat(result.success()).isEqualTo(1);
        assertThat(result.blocked()).isEqualTo(REQUEST_COUNT - 1);
        assertThat(result.otherError()).isEqualTo(0);
        assertThat(bookRepository.findById(bookId).orElseThrow().getStockQuantity()).isEqualTo(10);
        assertThat(orderRepository.findById(orderId).orElseThrow().getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    @DisplayName("같은 주문을 10번 동시에 결제해도 1번만 성공한다 (중복 결제 방지)")
    void payAtTheSameTime() throws InterruptedException {
        Result result = sendAtTheSameTime(() -> orderPaymentService.payOrder(memberId, orderId, 30000));

        assertThat(result.success()).isEqualTo(1);
        assertThat(result.blocked()).isEqualTo(REQUEST_COUNT - 1);
        assertThat(result.otherError()).isEqualTo(0);
        assertThat(orderRepository.findById(orderId).orElseThrow().getStatus()).isEqualTo(OrderStatus.PAID);
    }

    @Test
    @DisplayName("결제 5번·취소 5번을 동시에 보내도 취소는 1번만 성공하고 재고는 한 번만 복구된다")
    void payAndCancelAtTheSameTime() throws InterruptedException {
        ExecutorService executor = Executors.newFixedThreadPool(REQUEST_COUNT);
        CountDownLatch ready = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(REQUEST_COUNT);

        AtomicInteger paySuccess = new AtomicInteger();
        AtomicInteger cancelSuccess = new AtomicInteger();
        AtomicInteger blocked = new AtomicInteger();
        AtomicInteger otherError = new AtomicInteger();

        for (int i = 0; i < REQUEST_COUNT; i++) {
            boolean isPay = i % 2 == 0;   // 결제·취소를 번갈아 섞는다
            executor.submit(() -> {
                try {
                    ready.await();
                    if (isPay) {
                        orderPaymentService.payOrder(memberId, orderId, 30000);
                        paySuccess.incrementAndGet();
                    } else {
                        orderPaymentService.cancelOrder(memberId, orderId);
                        cancelSuccess.incrementAndGet();
                    }
                } catch (CustomException e) {
                    if (e.getErrorCode() == ErrorCode.INVALID_ORDER_STATUS) {
                        blocked.incrementAndGet();
                    } else {
                        otherError.incrementAndGet();
                    }
                } catch (Exception e) {
                    System.out.println("[교차요청-에러] " + e.getClass().getName() + " : " + e.getMessage());
                    otherError.incrementAndGet();
                } finally {
                    done.countDown();
                }
            });
        }

        ready.countDown();
        done.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        // 결제는 많아야 1번 (결제가 먼저 잡으면 1번, 취소가 먼저 잡으면 0번)
        // 취소는 정확히 1번, 나머지는 모두 상태 때문에 막힌다
        assertThat(paySuccess.get()).isBetween(0, 1);
        assertThat(cancelSuccess.get()).isEqualTo(1);
        assertThat(paySuccess.get() + cancelSuccess.get() + blocked.get()).isEqualTo(REQUEST_COUNT);
        assertThat(otherError.get()).isEqualTo(0);

        // 재고는 한 번만 복구되고, 최종 상태는 취소
        assertThat(bookRepository.findById(bookId).orElseThrow().getStockQuantity()).isEqualTo(10);
        assertThat(orderRepository.findById(orderId).orElseThrow().getStatus()).isEqualTo(OrderStatus.CANCELLED);

        // 장바구니 복원은 "결제 후 취소"일 때만 (결제 전 취소면 장바구니에서 지운 적이 없으니 복원 없음)
        List<CartItem> cartItems = cartRepository.findByMemberId(memberId)
                .map(cart -> cartItemRepository.findAllByCartId(cart.getId()))
                .orElse(List.of());
        if (paySuccess.get() == 1) {
            assertThat(cartItems).hasSize(1);
            assertThat(cartItems.get(0).getQuantity()).isEqualTo(3);
        } else {
            assertThat(cartItems).isEmpty();
        }
    }
}
