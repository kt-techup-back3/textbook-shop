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
import java.util.Map;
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
 * 같은 회원이 같은 교재를 "동시에" 담아도 500 에러가 나거나 수량이 사라지지 않는지 확인합니다.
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
        Result result = sendAtTheSameTime(() -> cartService.addCartItem(memberId, addRequest(bookId, 1)));

        // 500 으로 끝난 요청이 없어야 한다 (성공 아니면 409)
        assertThat(result.otherError()).isEqualTo(0);
        assertThat(result.success()).isGreaterThanOrEqualTo(1);
        assertThat(result.success() + result.conflict()).isEqualTo(REQUEST_COUNT);

        // 장바구니도, 장바구니 항목도 하나씩만 생긴다
        List<CartItem> items = findItems();
        assertThat(items).hasSize(1);
        // 성공한 요청은 하나도 사라지지 않고 모두 수량으로 더해진다
        assertThat(items.get(0).getQuantity()).isEqualTo(result.success());
    }

    @Test
    @DisplayName("이미 담긴 교재를 9번 동시에 더 담으면 수량이 하나도 사라지지 않고 모두 더해진다")
    void addExistingBookAtTheSameTime() throws InterruptedException {
        cartService.addCartItem(memberId, addRequest(bookId, 1));

        Result result = sendAtTheSameTime(9, () -> cartService.addCartItem(memberId, addRequest(bookId, 1)));

        assertThat(result.success()).isEqualTo(9);
        assertThat(findItems()).singleElement()
                .extracting(CartItem::getQuantity).isEqualTo(10);
    }

    @Test
    @DisplayName("이미 담긴 교재에 취소 복원이 동시에 9번 와도 수량이 모두 더해진다")
    void restoreExistingBookAtTheSameTime() throws InterruptedException {
        cartService.addCartItem(memberId, addRequest(bookId, 1));

        Result result = sendAtTheSameTime(9,
                () -> cartService.restoreCartItemsAfterCancel(memberId, Map.of(bookId, 1)));

        assertThat(result.success()).isEqualTo(9);
        assertThat(findItems()).singleElement()
                .extracting(CartItem::getQuantity).isEqualTo(10);
    }

    @Test
    @DisplayName("장바구니가 없을 때 취소 복원이 동시에 와도 500 없이 성공 또는 409(CONCURRENT_UPDATE)로 끝난다")
    void restoreWithoutCartAtTheSameTime() throws InterruptedException {
        Result result = sendAtTheSameTime(
                () -> cartService.restoreCartItemsAfterCancel(memberId, Map.of(bookId, 1)));

        assertThat(result.otherError()).isEqualTo(0);
        assertThat(result.success()).isGreaterThanOrEqualTo(1);
        // 성공한 요청의 수량은 모두 남아 있어야 한다
        assertThat(findItems()).singleElement()
                .extracting(CartItem::getQuantity).isEqualTo(result.success());
    }

    /** 결과 집계: 성공 / 동시 요청 충돌(409) / 그 밖의 에러 */
    record Result(int success, int conflict, int otherError) {
    }

    private Result sendAtTheSameTime(Runnable action) throws InterruptedException {
        return sendAtTheSameTime(REQUEST_COUNT, action);
    }

    /** 같은 요청을 requestCount 번 동시에 보낸다 */
    private Result sendAtTheSameTime(int requestCount, Runnable action) throws InterruptedException {
        ExecutorService executor = Executors.newFixedThreadPool(requestCount);
        CountDownLatch ready = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(requestCount);

        AtomicInteger success = new AtomicInteger();
        AtomicInteger conflict = new AtomicInteger();
        AtomicInteger otherError = new AtomicInteger();

        for (int i = 0; i < requestCount; i++) {
            executor.submit(() -> {
                try {
                    ready.await();
                    action.run();
                    success.incrementAndGet();
                } catch (CustomException e) {
                    if (e.getErrorCode() == ErrorCode.CONCURRENT_UPDATE) {
                        conflict.incrementAndGet();
                    } else {
                        otherError.incrementAndGet();
                    }
                } catch (Exception e) {
                    System.out.println("[장바구니 동시요청-에러] " + e.getClass().getName() + " : " + e.getMessage());
                    otherError.incrementAndGet();
                } finally {
                    done.countDown();
                }
            });
        }

        ready.countDown();
        assertThat(done.await(30, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();
        return new Result(success.get(), conflict.get(), otherError.get());
    }

    private List<CartItem> findItems() {
        return cartRepository.findByMemberId(memberId)
                .map(cart -> cartItemRepository.findAllByCartId(cart.getId()))
                .orElseThrow();
    }

    private CartAddRequest addRequest(Long bookId, int quantity) {
        CartAddRequest request = new CartAddRequest();
        ReflectionTestUtils.setField(request, "bookId", bookId);
        ReflectionTestUtils.setField(request, "quantity", quantity);
        return request;
    }
}
