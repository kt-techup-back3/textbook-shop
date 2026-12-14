package com.stacktion.textbook.order.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.cart.dto.CartAddRequest;
import com.stacktion.textbook.cart.dto.CartItemResponse;
import com.stacktion.textbook.cart.service.CartService;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.member.repository.MemberRepository;
import com.stacktion.textbook.order.dto.OrderCreateRequest;
import com.stacktion.textbook.order.dto.OrderItemRequest;
import com.stacktion.textbook.order.dto.OrderResponse;
import com.stacktion.textbook.order.repository.OrderRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

/**
 * 모의 결제 · 주문 취소 테스트 (H2 메모리 DB 사용)
 * 주문은 OrderService.createOrder 로 실제로 만든 뒤 결제·취소해 본다.
 */
@SpringBootTest
@Transactional
class OrderPaymentServiceTest {

    @Autowired
    private OrderPaymentService orderPaymentService;

    @Autowired
    private OrderService orderService;

    @Autowired
    private CartService cartService;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private OrderRepository orderRepository;

    private Member member;
    private Member otherMember;

    @BeforeEach
    void setUp() {
        member = memberRepository.save(Member.builder()
                .email("pay@test.com")
                .password("pw")
                .name("결제자")
                .build());
        otherMember = memberRepository.save(Member.builder()
                .email("other@test.com")
                .password("pw")
                .name("다른사람")
                .build());
    }

    // ===== 테스트 도우미 =====

    private Book saveBook(int price, int stock) {
        return bookRepository.save(new Book("자바 교재", "저자", "출판사", null,
                "IT", "설명", price, stock, null, null));
    }

    /** 주문 생성 (재고 차감까지 실제로 일어남) */
    private OrderResponse order(Long memberId, Long bookId, int quantity) {
        OrderCreateRequest request = new OrderCreateRequest(List.of(new OrderItemRequest(bookId, quantity)));
        return orderService.createOrder(memberId, request);
    }

    /** 장바구니에 담기 (CartAddRequest 는 생성자가 없어서 값을 직접 넣음) */
    private void addToCart(Long memberId, Long bookId, int quantity) {
        CartAddRequest request = new CartAddRequest();
        ReflectionTestUtils.setField(request, "bookId", bookId);
        ReflectionTestUtils.setField(request, "quantity", quantity);
        cartService.addCartItem(memberId, request);
    }

    // =====================================================================
    // 1. 모의 결제
    // =====================================================================

    @Test
    @DisplayName("결제 성공: 금액이 맞으면 PAID")
    void pay_success() {
        Book book = saveBook(15000, 10);
        OrderResponse created = order(member.getId(), book.getId(), 3);

        OrderResponse paid = orderPaymentService.payOrder(member.getId(), created.orderId(), 45000);

        assertThat(paid.status()).isEqualTo("PAID");
        assertThat(paid.totalPrice()).isEqualTo(45000);
        assertThat(book.getStockQuantity()).isEqualTo(7);   // 결제는 재고를 바꾸지 않음
    }

    @Test
    @DisplayName("결제 성공하면 산 교재만 장바구니에서 지워진다")
    void pay_clearsBoughtItemsFromCart() {
        Book bought = saveBook(10000, 10);
        Book notBought = saveBook(20000, 10);
        addToCart(member.getId(), bought.getId(), 2);
        addToCart(member.getId(), notBought.getId(), 1);

        OrderResponse created = order(member.getId(), bought.getId(), 2);
        orderPaymentService.payOrder(member.getId(), created.orderId(), 20000);

        List<CartItemResponse> cartItems = cartService.getCart(member.getId()).getItems();
        assertThat(cartItems).hasSize(1);
        assertThat(cartItems.get(0).getBookId()).isEqualTo(notBought.getId());
    }

    @Test
    @DisplayName("금액이 다르면 PAYMENT_FAILED, 상태는 결제대기 그대로")
    void pay_wrongAmount() {
        Book book = saveBook(15000, 10);
        OrderResponse created = order(member.getId(), book.getId(), 1);

        CustomException e = assertThrows(CustomException.class,
                () -> orderPaymentService.payOrder(member.getId(), created.orderId(), 14999));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PAYMENT_FAILED);
    }

    @Test
    @DisplayName("이미 결제한 주문을 또 결제하면 INVALID_ORDER_STATUS (중복 결제 방지)")
    void pay_twice() {
        Book book = saveBook(10000, 10);
        OrderResponse created = order(member.getId(), book.getId(), 1);
        orderPaymentService.payOrder(member.getId(), created.orderId(), 10000);

        CustomException e = assertThrows(CustomException.class,
                () -> orderPaymentService.payOrder(member.getId(), created.orderId(), 10000));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_ORDER_STATUS);
    }

    @Test
    @DisplayName("취소된 주문을 결제하면 INVALID_ORDER_STATUS")
    void pay_cancelledOrder() {
        Book book = saveBook(10000, 10);
        OrderResponse created = order(member.getId(), book.getId(), 1);
        orderPaymentService.cancelOrder(member.getId(), created.orderId());

        CustomException e = assertThrows(CustomException.class,
                () -> orderPaymentService.payOrder(member.getId(), created.orderId(), 10000));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_ORDER_STATUS);
    }

    @Test
    @DisplayName("없는 주문을 결제하면 ORDER_NOT_FOUND")
    void pay_orderNotFound() {
        CustomException e = assertThrows(CustomException.class,
                () -> orderPaymentService.payOrder(member.getId(), 999999L, 10000));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.ORDER_NOT_FOUND);
    }

    @Test
    @DisplayName("남의 주문을 결제하면 FORBIDDEN")
    void pay_othersOrder() {
        Book book = saveBook(10000, 10);
        OrderResponse created = order(otherMember.getId(), book.getId(), 1);

        CustomException e = assertThrows(CustomException.class,
                () -> orderPaymentService.payOrder(member.getId(), created.orderId(), 10000));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
    }

    // =====================================================================
    // 2. 주문 취소
    // =====================================================================

    @Test
    @DisplayName("결제대기 주문 취소: CANCELLED + 재고 복구")
    void cancel_pendingOrder() {
        Book book = saveBook(10000, 10);
        OrderResponse created = order(member.getId(), book.getId(), 3);
        assertThat(book.getStockQuantity()).isEqualTo(7);

        OrderResponse cancelled = orderPaymentService.cancelOrder(member.getId(), created.orderId());

        assertThat(cancelled.status()).isEqualTo("CANCELLED");
        assertThat(book.getStockQuantity()).isEqualTo(10);
    }

    @Test
    @DisplayName("결제완료 주문 취소(모의 환불): CANCELLED + 재고 복구")
    void cancel_paidOrder() {
        Book book = saveBook(10000, 10);
        OrderResponse created = order(member.getId(), book.getId(), 2);
        orderPaymentService.payOrder(member.getId(), created.orderId(), 20000);

        OrderResponse cancelled = orderPaymentService.cancelOrder(member.getId(), created.orderId());

        assertThat(cancelled.status()).isEqualTo("CANCELLED");
        assertThat(book.getStockQuantity()).isEqualTo(10);
    }

    @Test
    @DisplayName("품절됐던 교재도 취소하면 재고가 돌아오고 ON_SALE 로 바뀐다")
    void cancel_soldOutBackToOnSale() {
        Book book = saveBook(10000, 2);
        OrderResponse created = order(member.getId(), book.getId(), 2);
        assertThat(book.getStatus()).isEqualTo(Book.Status.SOLD_OUT);

        orderPaymentService.cancelOrder(member.getId(), created.orderId());

        assertThat(book.getStockQuantity()).isEqualTo(2);
        assertThat(book.getStatus()).isEqualTo(Book.Status.ON_SALE);
    }

    @Test
    @DisplayName("이미 취소한 주문을 또 취소하면 INVALID_ORDER_STATUS, 재고는 한 번만 복구")
    void cancel_twice() {
        Book book = saveBook(10000, 10);
        OrderResponse created = order(member.getId(), book.getId(), 3);
        orderPaymentService.cancelOrder(member.getId(), created.orderId());

        CustomException e = assertThrows(CustomException.class,
                () -> orderPaymentService.cancelOrder(member.getId(), created.orderId()));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_ORDER_STATUS);
        assertThat(book.getStockQuantity()).isEqualTo(10);
    }

    @Test
    @DisplayName("없는 주문을 취소하면 ORDER_NOT_FOUND")
    void cancel_orderNotFound() {
        CustomException e = assertThrows(CustomException.class,
                () -> orderPaymentService.cancelOrder(member.getId(), 999999L));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.ORDER_NOT_FOUND);
    }

    @Test
    @DisplayName("남의 주문을 취소하면 FORBIDDEN, 재고는 그대로")
    void cancel_othersOrder() {
        Book book = saveBook(10000, 10);
        OrderResponse created = order(otherMember.getId(), book.getId(), 3);

        CustomException e = assertThrows(CustomException.class,
                () -> orderPaymentService.cancelOrder(member.getId(), created.orderId()));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
        assertThat(book.getStockQuantity()).isEqualTo(7);
    }

    // =====================================================================
    // 3. 결제 취소 → 장바구니 복원 / 취소 사유
    // =====================================================================

    @Test
    @DisplayName("결제완료 주문을 취소하면 교재가 장바구니에 다시 담기고 사유가 남는다")
    void cancel_paidOrder_restoresCartAndSavesReason() {
        Book book = saveBook(10000, 10);
        addToCart(member.getId(), book.getId(), 2);
        OrderResponse created = order(member.getId(), book.getId(), 2);
        orderPaymentService.payOrder(member.getId(), created.orderId(), 20000);
        assertThat(cartService.getCart(member.getId()).getItems()).isEmpty();   // 결제하면 장바구니에서 빠짐

        orderPaymentService.cancelOrder(member.getId(), created.orderId(), "단순 변심");

        List<CartItemResponse> cartItems = cartService.getCart(member.getId()).getItems();
        assertThat(cartItems).hasSize(1);
        assertThat(cartItems.get(0).getBookId()).isEqualTo(book.getId());
        assertThat(cartItems.get(0).getQuantity()).isEqualTo(2);
        assertThat(orderRepository.findById(created.orderId()).orElseThrow().getCancelReason())
                .isEqualTo("단순 변심");
    }

    @Test
    @DisplayName("결제완료 취소: 장바구니에 같은 교재가 있으면 수량을 더한다")
    void cancel_paidOrder_addsToExistingCartItem() {
        Book book = saveBook(10000, 10);
        OrderResponse created = order(member.getId(), book.getId(), 2);
        orderPaymentService.payOrder(member.getId(), created.orderId(), 20000);
        addToCart(member.getId(), book.getId(), 1);   // 결제 뒤에 같은 교재를 또 담아 둔 상태

        orderPaymentService.cancelOrder(member.getId(), created.orderId(), "기타: 다른 반으로 옮겼어요");

        List<CartItemResponse> cartItems = cartService.getCart(member.getId()).getItems();
        assertThat(cartItems).hasSize(1);
        assertThat(cartItems.get(0).getQuantity()).isEqualTo(3);
    }

    @Test
    @DisplayName("결제대기 주문 취소는 장바구니를 건드리지 않는다 (수량이 두 배가 되지 않음)")
    void cancel_pendingOrder_doesNotTouchCart() {
        Book book = saveBook(10000, 10);
        addToCart(member.getId(), book.getId(), 2);
        OrderResponse created = order(member.getId(), book.getId(), 2);

        orderPaymentService.cancelOrder(member.getId(), created.orderId(), "결제 실패");

        List<CartItemResponse> cartItems = cartService.getCart(member.getId()).getItems();
        assertThat(cartItems).hasSize(1);
        assertThat(cartItems.get(0).getQuantity()).isEqualTo(2);
    }

    @Test
    @DisplayName("판매중지된 교재는 결제 취소해도 장바구니에 다시 담지 않는다 (취소는 성공)")
    void cancel_paidOrder_skipsInactiveBook() {
        Book book = saveBook(10000, 10);
        OrderResponse created = order(member.getId(), book.getId(), 2);
        orderPaymentService.payOrder(member.getId(), created.orderId(), 20000);
        ReflectionTestUtils.setField(book, "status", Book.Status.INACTIVE);

        OrderResponse cancelled = orderPaymentService.cancelOrder(member.getId(), created.orderId(), null);

        assertThat(cancelled.status()).isEqualTo("CANCELLED");
        assertThat(cartService.getCart(member.getId()).getItems()).isEmpty();
        assertThat(orderRepository.findById(created.orderId()).orElseThrow().getCancelReason()).isNull();
    }
}
