package com.stacktion.textbook.cart.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.cart.dto.CartAddRequest;
import com.stacktion.textbook.cart.entity.CartItem;
import com.stacktion.textbook.cart.repository.CartItemRepository;
import com.stacktion.textbook.cart.repository.CartRepository;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.member.repository.MemberRepository;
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
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 같은 회원이 같은 교재를 "동시에" 처음 담아도 500 에러가 나지 않는지 확인합니다.
 * (담기 버튼 더블클릭, 여러 탭에서 동시에 담기 같은 상황)
 *
 * ⚠️ @Transactional 을 붙이지 않아요. 스레드마다 각자 트랜잭션으로 DB에 접근해야 unique 제약이 시험돼요.
 */
@SpringBootTest(properties = "spring.jpa.show-sql=false")
class CartConcurrencyTest {

    private static final int REQUEST_COUNT = 10;

    @Autowired
    private CartService cartService;

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private CartItemRepository cartItemRepository;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private MemberRepository memberRepository;

    private Long memberId;
    private Long bookId;

    @BeforeEach
    void setUp() {
        Member member = memberRepository.save(Member.builder()
                .email("cart-concurrency@test.com")
                .password("pw")
                .name("동시담기")
                .build());
        memberId = member.getId();

        Book book = bookRepository.save(new Book("동시 담기 교재", "저자", "출판사", null,
                "IT", "설명", 10000, 100, null, null));
        bookId = book.getId();
    }

    @AfterEach
    void cleanUp() {
        cartRepository.findByMemberId(memberId).ifPresent(cart -> {
            cartItemRepository.deleteAll(cartItemRepository.findAllByCartId(cart.getId()));
            cartRepository.delete(cart);
        });
        bookRepository.deleteById(bookId);
        memberRepository.deleteById(memberId);
    }

    @Test
    @DisplayName("장바구니가 없는 회원이 같은 교재를 10번 동시에 담아도 500 없이 성공 또는 409(CONCURRENT_UPDATE)로 끝난다")
    void addSameBookAtTheSameTime() throws InterruptedException {
        ExecutorService executor = Executors.newFixedThreadPool(REQUEST_COUNT);
        CountDownLatch ready = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(REQUEST_COUNT);

        AtomicInteger success = new AtomicInteger();
        AtomicInteger conflict = new AtomicInteger();
        AtomicInteger otherError = new AtomicInteger();

        for (int i = 0; i < REQUEST_COUNT; i++) {
            executor.submit(() -> {
                try {
                    ready.await();
                    cartService.addCartItem(memberId, addRequest(bookId, 1));
                    success.incrementAndGet();
                } catch (CustomException e) {
                    if (e.getErrorCode() == ErrorCode.CONCURRENT_UPDATE) {
                        conflict.incrementAndGet();
                    } else {
                        otherError.incrementAndGet();
                    }
                } catch (Exception e) {
                    System.out.println("[동시담기-에러] " + e.getClass().getName() + " : " + e.getMessage());
                    otherError.incrementAndGet();
                } finally {
                    done.countDown();
                }
            });
        }

        ready.countDown();
        done.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        // 500 으로 끝난 요청이 없어야 한다 (성공 아니면 409)
        assertThat(otherError.get()).isEqualTo(0);
        assertThat(success.get()).isGreaterThanOrEqualTo(1);
        assertThat(success.get() + conflict.get()).isEqualTo(REQUEST_COUNT);

        // 장바구니도, 장바구니 항목도 하나씩만 생긴다
        List<CartItem> items = cartRepository.findByMemberId(memberId)
                .map(cart -> cartItemRepository.findAllByCartId(cart.getId()))
                .orElseThrow();
        assertThat(items).hasSize(1);
        assertThat(items.get(0).getQuantity()).isBetween(1, success.get());
    }

    private CartAddRequest addRequest(Long bookId, int quantity) {
        CartAddRequest request = new CartAddRequest();
        ReflectionTestUtils.setField(request, "bookId", bookId);
        ReflectionTestUtils.setField(request, "quantity", quantity);
        return request;
    }
}
