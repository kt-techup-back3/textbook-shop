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
 *
 * ⚠️ 여기엔 @Transactional을 붙이지 않아요.
 *    진짜 여러 스레드가 각자 트랜잭션으로 DB에 접근해야 락이 제대로 시험되기 때문이에요.
 *    대신 테스트가 끝나면 @AfterEach에서 직접 데이터를 지워요.
 */
@SpringBootTest
class OrderConcurrencyTest {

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

    /** 결과 집계: 성공 / 재고부족 / 그 밖의 에러 */
    record Result(int success, int outOfStock, int otherError) {
    }

    @AfterEach
    void cleanUp() {
        orderRepository.deleteAll();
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
    private Result orderAtTheSameTime() throws InterruptedException {
        int userCount = memberIds.size();
        ExecutorService executor = Executors.newFixedThreadPool(32);   // 직원 32명이 동시에 일함
        CountDownLatch done = new CountDownLatch(userCount);            // "다 끝났어?" 카운터

        AtomicInteger success = new AtomicInteger();
        AtomicInteger outOfStock = new AtomicInteger();
        AtomicInteger otherError = new AtomicInteger();

        for (Long memberId : memberIds) {
            executor.submit(() -> {
                try {
                    orderService.createOrder(memberId,
                            new OrderCreateRequest(List.of(new OrderItemRequest(bookId, 1))));
                    success.incrementAndGet();
                } catch (CustomException e) {
                    if (e.getErrorCode() == ErrorCode.OUT_OF_STOCK) {
                        outOfStock.incrementAndGet();
                    } else {
                        otherError.incrementAndGet();
                    }
                } catch (Exception e) {
                    otherError.incrementAndGet();
                } finally {
                    done.countDown();   // 한 명 끝날 때마다 카운터 -1
                }
            });
        }

        done.await(30, TimeUnit.SECONDS);   // 카운터가 0 될 때까지(=전부 끝날 때까지) 기다림
        executor.shutdown();

        return new Result(success.get(), outOfStock.get(), otherError.get());
    }

    private Book reloadBook() {
        return bookRepository.findById(bookId).orElseThrow();
    }

    @Test
    @DisplayName("재고 100개를 100명이 동시에 주문하면 → 100명 성공, 재고 0, SOLD_OUT")
    void hundredUsers_hundredStock() throws InterruptedException {
        prepare(100, 100);

        Result result = orderAtTheSameTime();

        System.out.println("[동시성] 성공=" + result.success()
                + ", 재고부족=" + result.outOfStock() + ", 기타에러=" + result.otherError());

        Book book = reloadBook();
        assertThat(result.success()).isEqualTo(100);
        assertThat(result.otherError()).isZero();
        assertThat(book.getStockQuantity()).isZero();
        assertThat(book.getStatus()).isEqualTo(Book.Status.SOLD_OUT);
    }

    @Test
    @DisplayName("재고 50개를 100명이 동시에 주문하면 → 50명 성공, 50명 재고부족, 재고 0")
    void hundredUsers_fiftyStock() throws InterruptedException {
        prepare(50, 100);

        Result result = orderAtTheSameTime();

        System.out.println("[동시성] 성공=" + result.success()
                + ", 재고부족=" + result.outOfStock() + ", 기타에러=" + result.otherError());

        assertThat(result.success()).isEqualTo(50);
        assertThat(result.outOfStock()).isEqualTo(50);
        assertThat(result.otherError()).isZero();
        assertThat(reloadBook().getStockQuantity()).isZero();
    }
}