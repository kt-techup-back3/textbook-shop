package com.stacktion.textbook.order.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.member.repository.MemberRepository;
import com.stacktion.textbook.order.dto.OrderCreateRequest;
import com.stacktion.textbook.order.dto.OrderItemRequest;
import com.stacktion.textbook.order.repository.OrderRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 재고 동시성 테스트: 여러 명이 "동시에" 주문해도 재고가 정확한지 확인합니다.
 * 🔒 비관적 락 vs 📝 낙관적 락 vs ⚡ 조건부 UPDATE 결과와 걸린 시간을 비교해요.
 *
 * ⚠️ 여기엔 @Transactional을 붙이지 않아요.
 *    진짜 여러 스레드가 각자 트랜잭션으로 DB에 접근해야 락이 제대로 시험되기 때문이에요.
 */
@SpringBootTest(properties = "spring.jpa.show-sql=false")
class OrderConcurrencyTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private OptimisticOrderFacade optimisticOrderFacade;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private MemberRepository memberRepository;

    private Long bookId;
    private final List<Long> memberIds = new ArrayList<>();

    /** 주문 한 건을 어떤 방식으로 할지 */
    interface OrderAction {
        void order(Long memberId, OrderCreateRequest request) throws Exception;
    }

    /** 결과 집계: 성공 / 재고부족 / 그 밖의 에러 / 걸린 시간 */
    record Result(int success, int outOfStock, int otherError, long millis) {
    }

    @AfterEach
    void cleanUp() {
        // 이 테스트에서 만든 회원의 주문만 지워요 (내 DB에 있는 다른 주문은 그대로!)
        orderRepository.deleteAll(orderRepository.findAll().stream()
                .filter(order -> memberIds.contains(order.getMember().getId()))
                .toList());
        bookRepository.deleteById(bookId);
        memberRepository.deleteAllById(memberIds);
        memberIds.clear();
    }

    /** 재고 stock개인 교재 1권 + 회원 userCount명 준비 */
    private void prepare(int stock, int userCount) {
        Book book = bookRepository.save(new Book("동시성 교재", "저자", "출판사", null,
                "IT", "설명", 10000, stock, null, null));
        bookId = book.getId();

        for (int i = 0; i < userCount; i++) {
            Member member = memberRepository.save(Member.builder()
                    .email("concurrency" + i + "@test.com")
                    .password("pw")
                    .name("유저" + i)
                    .build());
            memberIds.add(member.getId());
        }
    }

    /** 모든 회원이 "동시에" 1권씩 주문 */
    private Result orderAtTheSameTime(OrderAction action) throws InterruptedException {
        int userCount = memberIds.size();
        ExecutorService executor = Executors.newFixedThreadPool(32);   // 직원 32명이 동시에 일함
        CountDownLatch done = new CountDownLatch(userCount);            // "다 끝났어?" 카운터

        AtomicInteger success = new AtomicInteger();
        AtomicInteger outOfStock = new AtomicInteger();
        AtomicInteger otherError = new AtomicInteger();

        long start = System.currentTimeMillis();

        for (Long memberId : memberIds) {
            executor.submit(() -> {
                try {
                    action.order(memberId,
                            new OrderCreateRequest(List.of(new OrderItemRequest(bookId, 1))));
                    success.incrementAndGet();
                } catch (CustomException e) {
                    if (e.getErrorCode() == ErrorCode.OUT_OF_STOCK) {
                        outOfStock.incrementAndGet();
                    } else {
                        otherError.incrementAndGet();
                    }
                } catch (Exception e) {
                    if (otherError.incrementAndGet() <= 3) {   // 처음 3개만 출력
                        System.out.println("[동시성-에러] " + e.getClass().getName() + " : " + e.getMessage());
                    }
                } finally {
                    done.countDown();
                }
            });
        }

        done.await(60, TimeUnit.SECONDS);
        executor.shutdown();

        long millis = System.currentTimeMillis() - start;
        return new Result(success.get(), outOfStock.get(), otherError.get(), millis);
    }

    private Book reloadBook() {
        return bookRepository.findById(bookId).orElseThrow();
    }

    private void print(String title, Result r) {
        System.out.println("[동시성] " + title + " → 성공=" + r.success() + ", 재고부족=" + r.outOfStock()
                + ", 기타에러=" + r.otherError() + ", 시간=" + r.millis() + "ms");
    }

    // ===================== 🔒 비관적 락 =====================

    @Test
    @DisplayName("🔒 비관적 락: 재고 100개를 100명이 동시에 → 100명 성공, 재고 0, SOLD_OUT")
    void pessimistic_hundredStock() throws InterruptedException {
        prepare(100, 100);

        Result r = orderAtTheSameTime(orderService::createOrder);
        print("비관적 락 (재고 100)", r);

        Book book = reloadBook();
        assertThat(r.success()).isEqualTo(100);
        assertThat(r.otherError()).isZero();
        assertThat(book.getStockQuantity()).isZero();
        assertThat(book.getStatus()).isEqualTo(Book.Status.SOLD_OUT);
    }

    @Test
    @DisplayName("🔒 비관적 락: 재고 50개를 100명이 동시에 → 50명 성공, 50명 재고부족")
    void pessimistic_fiftyStock() throws InterruptedException {
        prepare(50, 100);

        Result r = orderAtTheSameTime(orderService::createOrder);
        print("비관적 락 (재고 50)", r);

        assertThat(r.success()).isEqualTo(50);
        assertThat(r.outOfStock()).isEqualTo(50);
        assertThat(r.otherError()).isZero();
        assertThat(reloadBook().getStockQuantity()).isZero();
    }

    // ===================== 📝 낙관적 락 =====================

    @Test
    @DisplayName("📝 낙관적 락: 재고 100개를 100명이 동시에 → 재시도 끝에 100명 성공, 재고 0")
    void optimistic_hundredStock() throws InterruptedException {
        prepare(100, 100);
        optimisticOrderFacade.resetRetryCount();

        Result r = orderAtTheSameTime(optimisticOrderFacade::createOrder);
        print("낙관적 락 (재고 100), 재시도=" + optimisticOrderFacade.getRetryCount() + "회", r);

        Book book = reloadBook();
        assertThat(r.success()).isEqualTo(100);
        assertThat(r.otherError()).isZero();
        assertThat(book.getStockQuantity()).isZero();
        assertThat(book.getStatus()).isEqualTo(Book.Status.SOLD_OUT);
    }

    @Test
    @DisplayName("📝 낙관적 락: 재고 50개를 100명이 동시에 → 50명 성공, 50명 재고부족")
    void optimistic_fiftyStock() throws InterruptedException {
        prepare(50, 100);
        optimisticOrderFacade.resetRetryCount();

        Result r = orderAtTheSameTime(optimisticOrderFacade::createOrder);
        print("낙관적 락 (재고 50), 재시도=" + optimisticOrderFacade.getRetryCount() + "회", r);

        assertThat(r.success()).isEqualTo(50);
        assertThat(r.outOfStock()).isEqualTo(50);
        assertThat(r.otherError()).isZero();
        assertThat(reloadBook().getStockQuantity()).isZero();
    }

    // ===================== ⚡ 조건부 UPDATE =====================

    @Test
    @DisplayName("⚡ 조건부 UPDATE: 재고 100개를 100명이 동시에 → 100명 성공, 재고 0, SOLD_OUT")
    void conditional_hundredStock() throws InterruptedException {
        prepare(100, 100);

        Result r = orderAtTheSameTime(orderService::createOrderWithConditionalUpdate);
        print("조건부 UPDATE (재고 100)", r);

        Book book = reloadBook();
        assertThat(r.success()).isEqualTo(100);
        assertThat(r.otherError()).isZero();
        assertThat(book.getStockQuantity()).isZero();
        assertThat(book.getStatus()).isEqualTo(Book.Status.SOLD_OUT);
    }

    @Test
    @DisplayName("⚡ 조건부 UPDATE: 재고 50개를 100명이 동시에 → 50명 성공, 50명 재고부족")
    void conditional_fiftyStock() throws InterruptedException {
        prepare(50, 100);

        Result r = orderAtTheSameTime(orderService::createOrderWithConditionalUpdate);
        print("조건부 UPDATE (재고 50)", r);

        Book book = reloadBook();
        assertThat(r.success()).isEqualTo(50);
        assertThat(r.outOfStock()).isEqualTo(50);
        assertThat(r.otherError()).isZero();
        assertThat(book.getStockQuantity()).isZero();
        assertThat(book.getStatus()).isEqualTo(Book.Status.SOLD_OUT);
    }
}