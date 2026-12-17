package com.stacktion.textbook.order.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.member.repository.MemberRepository;
import com.stacktion.textbook.order.dto.OrderCreateRequest;
import com.stacktion.textbook.order.dto.OrderItemRequest;
import com.stacktion.textbook.order.repository.OrderRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 락 대기 시간 점검: 앞 주문이 재고를 오래 잡고 있으면, 내 주문은 몇 초나 기다릴까?
 *
 * 상황: 누군가 교재 재고를 5초 동안 잠가 둔 상태(느린 주문이라고 생각)에서 내가 주문해요.
 *  - 대기 시간 제한이 없으면 → 5초를 다 기다렸다가 주문 성공 (MySQL 기본 제한은 50초)
 *  - 대기 시간 제한이 3초면   → 3초쯤에 "잠시 후 다시 시도" 로 빨리 실패
 *
 * 측정 결과 (로컬 MySQL)
 *  - 제한 없음: 주문 성공, 5,197ms 대기
 *  - 쿼리 힌트(jakarta.persistence.lock.timeout=3000): MySQL 이 지원하지 않아 무시됨 → 5,103ms 대기 후 성공
 *  - 연결 설정(innodb_lock_wait_timeout = 3): CannotAcquireLockException 으로 실패, 3,725ms 대기 ✅
 *
 * ⚠️ MySQL 전용 설정(application.yml 의 hikari.connection-init-sql)을 확인하는 테스트예요.
 *
 * ⚠️ @Tag("load"): 일부러 5초를 기다리는 테스트라 GitHub CI 에서는 빼고, 이클립스에서 직접 실행해요.
 */
@Tag("load")
@SpringBootTest(properties = "spring.jpa.show-sql=false")
class LockTimeoutTest {

    private static final long HOLD_MILLIS = 5000;   // 앞 주문이 재고를 잡고 있는 시간

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private EntityManager entityManager;

    private Long bookId;
    private Long memberId;

    @BeforeEach
    void setUp() {
        Book book = bookRepository.save(new Book("락 대기 테스트 교재", "저자", "출판사", null,
                "IT", "설명", 10000, 10, null, null));
        bookId = book.getId();

        Member member = memberRepository.save(Member.builder()
                .email("locktimeout@test.com")
                .password("pw")
                .name("락대기")
                .build());
        memberId = member.getId();
    }

    @AfterEach
    void cleanUp() {
        // 이 테스트에서 만든 회원의 주문만 지워요
        orderRepository.deleteAll(orderRepository.findAll().stream()
                .filter(order -> order.getMember().getId().equals(memberId))
                .toList());
        bookRepository.deleteById(bookId);
        memberRepository.deleteById(memberId);
    }

    @Test
    @DisplayName("⏱ 앞 주문이 재고를 5초 잡고 있을 때, 내 주문은 몇 초 기다리고 어떻게 끝나나?")
    void lockWaitTime() throws Exception {
        CountDownLatch locked = new CountDownLatch(1);
        ExecutorService executor = Executors.newSingleThreadExecutor();

        // (1) 앞 주문: 교재 재고를 잠그고 5초 동안 놓지 않아요
        Future<?> holder = executor.submit(() ->
                new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
                    entityManager.find(Book.class, bookId, LockModeType.PESSIMISTIC_WRITE);
                    locked.countDown();                 // "잠갔어!" 신호
                    try {
                        Thread.sleep(HOLD_MILLIS);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }));

        locked.await(10, TimeUnit.SECONDS);   // 앞 주문이 잠글 때까지 기다렸다가

        // (2) 내 주문: 같은 교재를 1권 주문하고, 얼마나 기다렸는지 잰다
        long start = System.nanoTime();
        String result;
        Exception error = null;
        try {
            orderService.createOrder(memberId,
                    new OrderCreateRequest(List.of(new OrderItemRequest(bookId, 1))));
            result = "주문 성공";
        } catch (Exception e) {
            error = e;
            result = "실패 (" + e.getClass().getSimpleName() + ")";
        }
        long waited = (System.nanoTime() - start) / 1_000_000;

        System.out.println("[락대기] 앞 주문이 " + HOLD_MILLIS + "ms 잡고 있을 때 → "
                + result + ", 기다린 시간=" + waited + "ms");

        holder.get(15, TimeUnit.SECONDS);
        executor.shutdown();

        // 3초 제한이 걸려서 5초를 다 기다리지 않고 실패해야 해요
        assertThat(error).isInstanceOf(PessimisticLockingFailureException.class);
        assertThat(waited).isLessThan(HOLD_MILLIS);
    }
}
