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
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 재고 부하 테스트: 인기 교재에 300명, 500명이 "동시에" 몰리면?
 * 🔒 비관적 락 vs ⚡ 조건부 UPDATE 의 정확성 + 대기 시간 + 처리량을 비교해요.
 *
 * 중간발표 질문 "주문이 몰리면 락 대기 시간과 처리량은?" 에 숫자로 답하기 위한 테스트예요.
 *
 * 공정한 비교를 위해
 *  - 맨 처음 몸풀기(워밍업) 주문을 두 방식 모두 100건씩 먼저 돌리고 (결과에서 제외)
 *  - 두 방식을 번갈아 실행해요 (비관 → 조건부 → 조건부 → 비관 → 비관 → 조건부)
 *
 * ⚠️ @Tag("load"): 오래 걸려서 GitHub CI 에서는 빼고, 이클립스에서 직접 실행해요.
 * ⚠️ 낙관적 락은 100명에서 이미 재시도 1,000회 이상이라 비교에서 뺐어요 (OrderConcurrencyTest 참고).
 */
@Tag("load")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)   // @Order 번호 순서대로 실행
@SpringBootTest(properties = "spring.jpa.show-sql=false")
class OrderLoadTest {

    @Autowired
    private OrderService orderService;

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

    /** 시간 묶음: 평균 / 95% / 최대 (ms) */
    record Stat(double avg, long p95, long max) {
    }

    /**
     * 결과 집계
     * - 성공 / 재고부족 / 그 밖의 에러
     * - 전체 걸린 시간, 처리량(초당 건수)
     * - 응답 시간: 요청을 넣은 순간 ~ 끝 (스레드를 기다리며 줄 선 시간 포함, 사용자가 느끼는 시간)
     * - 처리 시간: 스레드가 일을 시작한 순간 ~ 끝 (줄 선 시간 제외, 락 대기 + DB 작업)
     */
    record Result(int success, int outOfStock, int otherError, long totalMillis,
                  double perSecond, Stat response, Stat process) {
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
        Book book = bookRepository.save(new Book("부하 테스트 교재", "저자", "출판사", null,
                "IT", "설명", 10000, stock, null, null));
        bookId = book.getId();

        for (int i = 0; i < userCount; i++) {
            Member member = memberRepository.save(Member.builder()
                    .email("load" + i + "@test.com")      // 동시성 테스트(concurrency…)와 이메일이 겹치지 않게
                    .password("pw")
                    .name("부하" + i)
                    .build());
            memberIds.add(member.getId());
        }
    }

    /** 모든 회원이 "동시에" 1권씩 주문하고, 한 사람씩 걸린 시간도 잰다 */
    private Result orderAtTheSameTime(OrderAction action) throws InterruptedException {
        int userCount = memberIds.size();
        ExecutorService executor = Executors.newFixedThreadPool(32);   // 동시에 요청하는 사람 32명씩
        CountDownLatch done = new CountDownLatch(userCount);

        AtomicInteger success = new AtomicInteger();
        AtomicInteger outOfStock = new AtomicInteger();
        AtomicInteger otherError = new AtomicInteger();
        ConcurrentLinkedQueue<Long> responseMillis = new ConcurrentLinkedQueue<>();   // 응답 시간 (줄 선 시간 포함)
        ConcurrentLinkedQueue<Long> processMillis = new ConcurrentLinkedQueue<>();    // 처리 시간 (줄 선 시간 제외)

        long start = System.currentTimeMillis();

        for (Long memberId : memberIds) {
            long submittedAt = System.nanoTime();   // 요청을 넣은 순간 (= 번호표 뽑은 순간)
            executor.submit(() -> {
                long begin = System.nanoTime();     // 스레드가 일을 시작한 순간 (= 창구에 앉은 순간)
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
                        System.out.println("[부하-에러] " + e.getClass().getName() + " : " + e.getMessage());
                    }
                } finally {
                    long end = System.nanoTime();
                    responseMillis.add((end - submittedAt) / 1_000_000);
                    processMillis.add((end - begin) / 1_000_000);
                    done.countDown();
                }
            });
        }

        done.await(180, TimeUnit.SECONDS);   // 500명이라 넉넉하게 3분까지 기다려요
        executor.shutdown();

        long totalMillis = System.currentTimeMillis() - start;

        double perSecond = totalMillis == 0 ? 0 : userCount * 1000.0 / totalMillis;

        return new Result(success.get(), outOfStock.get(), otherError.get(),
                totalMillis, perSecond, toStat(responseMillis), toStat(processMillis));
    }

    /** 시간 목록 → 평균 / 95% / 최대 */
    private Stat toStat(ConcurrentLinkedQueue<Long> millis) {
        List<Long> sorted = new ArrayList<>(millis);
        sorted.sort(null);
        if (sorted.isEmpty()) {
            return new Stat(0, 0, 0);
        }
        double avg = sorted.stream().mapToLong(Long::longValue).average().orElse(0);
        long p95 = sorted.get((int) Math.ceil(sorted.size() * 0.95) - 1);
        long max = sorted.get(sorted.size() - 1);
        return new Stat(avg, p95, max);
    }

    private Book reloadBook() {
        return bookRepository.findById(bookId).orElseThrow();
    }

    private void print(String title, Result r) {
        System.out.printf("[부하] %s → 성공=%d, 재고부족=%d, 기타에러=%d | 전체=%dms, 처리량=%.1f건/초"
                        + " | 응답(줄 포함): 평균=%.0fms, 95%%=%dms, 최대=%dms"
                        + " | 처리(줄 제외): 평균=%.0fms, 95%%=%dms, 최대=%dms%n",
                title, r.success(), r.outOfStock(), r.otherError(), r.totalMillis(), r.perSecond(),
                r.response().avg(), r.response().p95(), r.response().max(),
                r.process().avg(), r.process().p95(), r.process().max());
    }

    // ===================== 🏃 몸풀기 (결과 제외) =====================

    @Test
    @Order(-2)
    @DisplayName("🏃 몸풀기 1: 비관적 락 100건 (결과 제외)")
    void warmUpPessimistic() throws InterruptedException {
        prepare(100, 100);
        orderAtTheSameTime(orderService::createOrder);
        System.out.println("[부하-몸풀기] 비관적 락 완료 (결과에 넣지 않아요)");
    }

    @Test
    @Order(-1)
    @DisplayName("🏃 몸풀기 2: 조건부 UPDATE 100건 (결과 제외)")
    void warmUpConditional() throws InterruptedException {
        prepare(100, 100);
        orderAtTheSameTime(orderService::createOrderWithConditionalUpdate);
        System.out.println("[부하-몸풀기] 조건부 UPDATE 완료 (결과에 넣지 않아요)");
    }

    // ===================== 300명: 비관 → 조건부 =====================

    @Test
    @Order(1)
    @DisplayName("🔒 비관적 락: 재고 300 / 300명 동시 → 전원 성공, 재고 0")
    void pessimistic_300() throws InterruptedException {
        prepare(300, 300);
        Result r = orderAtTheSameTime(orderService::createOrder);
        print("비관적 락 (재고 300 / 300명)", r);

        assertThat(r.success()).isEqualTo(300);
        assertThat(r.otherError()).isZero();
        assertThat(reloadBook().getStockQuantity()).isZero();
        assertThat(reloadBook().getStatus()).isEqualTo(Book.Status.SOLD_OUT);
    }

    @Test
    @Order(2)
    @DisplayName("⚡ 조건부 UPDATE: 재고 300 / 300명 동시 → 전원 성공, 재고 0")
    void conditional_300() throws InterruptedException {
        prepare(300, 300);
        Result r = orderAtTheSameTime(orderService::createOrderWithConditionalUpdate);
        print("조건부 UPDATE (재고 300 / 300명)", r);

        assertThat(r.success()).isEqualTo(300);
        assertThat(r.otherError()).isZero();
        assertThat(reloadBook().getStockQuantity()).isZero();
        assertThat(reloadBook().getStatus()).isEqualTo(Book.Status.SOLD_OUT);
    }

    // ===================== 500명: 조건부 → 비관 =====================

    @Test
    @Order(3)
    @DisplayName("⚡ 조건부 UPDATE: 재고 500 / 500명 동시 → 전원 성공, 재고 0")
    void conditional_500() throws InterruptedException {
        prepare(500, 500);
        Result r = orderAtTheSameTime(orderService::createOrderWithConditionalUpdate);
        print("조건부 UPDATE (재고 500 / 500명)", r);

        assertThat(r.success()).isEqualTo(500);
        assertThat(r.otherError()).isZero();
        assertThat(reloadBook().getStockQuantity()).isZero();
        assertThat(reloadBook().getStatus()).isEqualTo(Book.Status.SOLD_OUT);
    }

    @Test
    @Order(4)
    @DisplayName("🔒 비관적 락: 재고 500 / 500명 동시 → 전원 성공, 재고 0")
    void pessimistic_500() throws InterruptedException {
        prepare(500, 500);
        Result r = orderAtTheSameTime(orderService::createOrder);
        print("비관적 락 (재고 500 / 500명)", r);

        assertThat(r.success()).isEqualTo(500);
        assertThat(r.otherError()).isZero();
        assertThat(reloadBook().getStockQuantity()).isZero();
        assertThat(reloadBook().getStatus()).isEqualTo(Book.Status.SOLD_OUT);
    }

    // ===================== 품절 몰림: 비관 → 조건부 =====================

    @Test
    @Order(5)
    @DisplayName("🔒 비관적 락: 재고 100 / 500명 동시 (품절 몰림) → 100명 성공, 400명 재고부족")
    void pessimistic_500_rush() throws InterruptedException {
        prepare(100, 500);
        Result r = orderAtTheSameTime(orderService::createOrder);
        print("비관적 락 (재고 100 / 500명)", r);

        assertThat(r.success()).isEqualTo(100);
        assertThat(r.outOfStock()).isEqualTo(400);
        assertThat(r.otherError()).isZero();
        assertThat(reloadBook().getStockQuantity()).isZero();
    }

    @Test
    @Order(6)
    @DisplayName("⚡ 조건부 UPDATE: 재고 100 / 500명 동시 (품절 몰림) → 100명 성공, 400명 재고부족")
    void conditional_500_rush() throws InterruptedException {
        prepare(100, 500);
        Result r = orderAtTheSameTime(orderService::createOrderWithConditionalUpdate);
        print("조건부 UPDATE (재고 100 / 500명)", r);

        assertThat(r.success()).isEqualTo(100);
        assertThat(r.outOfStock()).isEqualTo(400);
        assertThat(r.otherError()).isZero();
        assertThat(reloadBook().getStockQuantity()).isZero();
    }
}