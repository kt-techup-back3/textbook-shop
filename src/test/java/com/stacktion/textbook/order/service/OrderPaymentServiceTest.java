package com.stacktion.textbook.order.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.cart.dto.CartAddRequest;
import com.stacktion.textbook.cart.dto.CartItemResponse;
import com.stacktion.textbook.cart.dto.CartSummaryResponse;
import com.stacktion.textbook.cart.service.CartService;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.member.repository.MemberRepository;
import com.stacktion.textbook.order.dto.OrderCreateRequest;
import com.stacktion.textbook.order.dto.OrderItemRequest;
import com.stacktion.textbook.order.dto.OrderResponse;
import com.stacktion.textbook.order.dto.PaymentInfoResponse;
import com.stacktion.textbook.order.entity.OrderStatus;
import com.stacktion.textbook.order.repository.OrderRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

/**
 * 모의 결제 · 주문 취소 테스트 (H2 메모리 DB 사용)
 * 주문은 OrderService.createOrder 로 실제로 만든 뒤 결제·취소해 본다.
 */
@SpringBootTest
@Transactional
@ExtendWith(OutputCaptureExtension.class)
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
    @DisplayName("금액이 다르면 PAYMENT_AMOUNT_MISMATCH, 상태는 결제대기 그대로")
    void pay_wrongAmount() {
        Book book = saveBook(15000, 10);
        OrderResponse created = order(member.getId(), book.getId(), 1);

        CustomException e = assertThrows(CustomException.class,
                () -> orderPaymentService.payOrder(member.getId(), created.orderId(), 14999));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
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
    // 1-2. 결제 금액 검증
    //    - 0원·음수는 400 (INVALID_INPUT)
    //    - 주문 금액과 1원이라도 다르면 402 (PAYMENT_AMOUNT_MISMATCH), 서버 로그에 기대·요청 금액을 남긴다
    //    - 실패해도 결제대기 그대로라 맞는 금액으로 다시 결제할 수 있다
    //    - 장바구니 결제 예정 금액 = 주문 총 금액 = 결제 금액
    //    - 배송비는 무료 정책(확정): 주문 금액과 상관없이 결제 금액 = 상품 합계, 배송비를 더하면 실패
    // =====================================================================

    @ParameterizedTest(name = "[{index}] {0}원 결제 → 400 INVALID_INPUT")
    @ValueSource(ints = {0, -1, -15000, Integer.MIN_VALUE})
    @DisplayName("결제 금액 검증: 0원·음수는 400, 결제대기·장바구니·재고는 그대로")
    void pay_zeroOrNegativeAmount_rejected(int amount) {
        Book book = saveBook(15000, 10);
        addToCart(member.getId(), book.getId(), 1);
        OrderResponse created = order(member.getId(), book.getId(), 1);

        CustomException e = assertThrows(CustomException.class,
                () -> orderPaymentService.payOrder(member.getId(), created.orderId(), amount));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT);
        assertNothingChanged(created.orderId(), book);
    }

    @ParameterizedTest(name = "[{index}] 주문 15000원에 {0}원 결제 → 402 PAYMENT_AMOUNT_MISMATCH")
    @ValueSource(ints = {1, 14999, 15001, Integer.MAX_VALUE})
    @DisplayName("결제 금액 검증: 1원 차이·극단값은 402, 로그에 기대·요청 금액, 결제대기·장바구니·재고는 그대로")
    void pay_mismatchedAmount_rejected(int amount, CapturedOutput output) {
        Book book = saveBook(15000, 10);
        addToCart(member.getId(), book.getId(), 1);
        OrderResponse created = order(member.getId(), book.getId(), 1);

        CustomException e = assertThrows(CustomException.class,
                () -> orderPaymentService.payOrder(member.getId(), created.orderId(), amount));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
        assertThat(output.getOut()).contains("결제 금액 불일치: orderId=" + created.orderId()
                + ", 기대 금액=15000, 요청 금액=" + amount);
        assertNothingChanged(created.orderId(), book);
    }

    /** 결제 실패 뒤: 주문은 결제대기, 장바구니에서 안 지워짐, 재고는 주문 때 1권 빠진 그대로 */
    private void assertNothingChanged(Long orderId, Book book) {
        assertThat(orderRepository.findById(orderId).orElseThrow().getStatus())
                .isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(cartService.getCart(member.getId()).getItems()).hasSize(1);
        assertThat(book.getStockQuantity()).isEqualTo(9);
    }

    @ParameterizedTest(name = "[{index}] {0}원 주문 → {0}원 결제 성공")
    @ValueSource(ints = {29999, 30000})
    @DisplayName("배송비 무료: 3만 원 경계 양쪽 모두 상품 합계 그대로 결제하면 성공")
    void pay_freeShipping_boundary_success(int price) {
        Book book = saveBook(price, 10);
        OrderResponse created = order(member.getId(), book.getId(), 1);

        OrderResponse paid = orderPaymentService.payOrder(member.getId(), created.orderId(), price);

        assertThat(paid.status()).isEqualTo("PAID");
        assertThat(paid.totalPrice()).isEqualTo(price);
    }

    @ParameterizedTest(name = "[{index}] {0}원 주문 → 배송비 3000원 붙여 결제 → 402")
    @ValueSource(ints = {29999, 30000})
    @DisplayName("배송비 무료: 배송비(3,000원)를 더한 금액으로 결제하면 402, 주문은 결제대기 그대로")
    void pay_withShippingFee_rejected(int price) {
        int amountWithShipping = price + 3000;   // 29999 → 32999, 30000 → 33000
        Book book = saveBook(price, 10);
        OrderResponse created = order(member.getId(), book.getId(), 1);

        CustomException e = assertThrows(CustomException.class,
                () -> orderPaymentService.payOrder(member.getId(), created.orderId(), amountWithShipping));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
        assertThat(orderRepository.findById(created.orderId()).orElseThrow().getStatus())
                .isEqualTo(OrderStatus.PENDING_PAYMENT);
    }

    @Test
    @DisplayName("결제 금액 검증: 틀린 금액으로 실패한 뒤 맞는 금액으로 다시 결제하면 성공")
    void pay_retryWithCorrectAmount_afterFailure() {
        Book book = saveBook(15000, 10);
        OrderResponse created = order(member.getId(), book.getId(), 2);

        assertThrows(CustomException.class,
                () -> orderPaymentService.payOrder(member.getId(), created.orderId(), 29999));
        OrderResponse paid = orderPaymentService.payOrder(member.getId(), created.orderId(), 30000);

        assertThat(paid.status()).isEqualTo("PAID");
    }

    @Test
    @DisplayName("금액 일치: 장바구니 결제 예정 금액 = 주문 총 금액 = 결제 금액, 그 금액으로 결제 성공")
    void pay_cartSummaryEqualsOrderTotalEqualsPayment() {
        Book bookA = saveBook(12500, 10);
        Book bookB = saveBook(8900, 10);
        Book notSelected = saveBook(30000, 10);
        addToCart(member.getId(), bookA.getId(), 3);   // 37500
        addToCart(member.getId(), bookB.getId(), 2);   // 17800
        addToCart(member.getId(), notSelected.getId(), 1);

        // (1) 체크한 두 항목만 금액 요약
        List<CartItemResponse> cartItems = cartService.getCart(member.getId()).getItems();
        List<Long> selectedIds = cartItems.stream()
                .filter(item -> !item.getBookId().equals(notSelected.getId()))
                .map(CartItemResponse::getCartItemId)
                .toList();
        CartSummaryResponse summary = cartService.getCartSummary(member.getId(), selectedIds);

        // (2) 결제 진행 → 받은 항목 그대로 주문 생성 (화면 cart.html 과 같은 흐름)
        List<CartItemResponse> checkoutItems = cartService.prepareCheckout(member.getId(), selectedIds);
        List<OrderItemRequest> orderItems = checkoutItems.stream()
                .map(item -> new OrderItemRequest(item.getBookId(), item.getQuantity()))
                .toList();
        OrderResponse created = orderService.createOrder(member.getId(), new OrderCreateRequest(orderItems));

        // (3) 세 금액이 모두 같다
        assertThat(summary.getItemCount()).isEqualTo(2);
        assertThat(summary.getPaymentPrice()).isEqualTo(55300);
        assertThat(created.totalPrice()).isEqualTo(summary.getPaymentPrice());

        // (4) 장바구니 결제 예정 금액 그대로 결제하면 성공, 산 교재만 장바구니에서 빠진다
        OrderResponse paid = orderPaymentService.payOrder(
                member.getId(), created.orderId(), summary.getPaymentPrice());
        assertThat(paid.status()).isEqualTo("PAID");
        assertThat(paid.totalPrice()).isEqualTo(summary.getPaymentPrice());
        assertThat(cartService.getCart(member.getId()).getItems())
                .extracting(CartItemResponse::getBookId)
                .containsExactly(notSelected.getId());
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

    // =====================================================================
    // 3. 교재 여러 종류 주문 취소
    //    취소할 때 교재 ID 순서로 정렬한 뒤 잠그는 코드(데드락 방지)는
    //    교재가 2종 이상일 때만 실제로 실행돼요. (JaCoCo 로 확인한 빈 곳 → ADR-002 추가 테스트)
    // =====================================================================

    /** 교재 2종 주문 (요청은 일부러 교재 ID 큰 것부터 보냄) */
    private OrderResponse orderTwoBooks(Long memberId, Book first, int firstQty, Book second, int secondQty) {
        OrderCreateRequest request = new OrderCreateRequest(List.of(
                new OrderItemRequest(second.getId(), secondQty),
                new OrderItemRequest(first.getId(), firstQty)));
        return orderService.createOrder(memberId, request);
    }

    @Test
    @DisplayName("교재 2종 결제대기 주문 취소: 교재마다 재고가 정확히 복구된다")
    void cancel_pendingOrder_twoBooks_restoresEachStock() {
        Book javaBook = saveBook(10000, 10);
        Book springBook = saveBook(20000, 5);
        OrderResponse created = orderTwoBooks(member.getId(), javaBook, 3, springBook, 2);
        assertThat(javaBook.getStockQuantity()).isEqualTo(7);
        assertThat(springBook.getStockQuantity()).isEqualTo(3);

        OrderResponse cancelled = orderPaymentService.cancelOrder(member.getId(), created.orderId());

        assertThat(cancelled.status()).isEqualTo("CANCELLED");
        assertThat(javaBook.getStockQuantity()).isEqualTo(10);
        assertThat(springBook.getStockQuantity()).isEqualTo(5);
    }

    @Test
    @DisplayName("교재 2종 결제완료 주문 취소: 재고가 교재마다 복구되고, 두 교재 모두 장바구니로 돌아온다")
    void cancel_paidOrder_twoBooks_restoresEachStockAndCart() {
        Book javaBook = saveBook(10000, 10);
        Book springBook = saveBook(20000, 5);
        OrderResponse created = orderTwoBooks(member.getId(), javaBook, 3, springBook, 2);
        orderPaymentService.payOrder(member.getId(), created.orderId(), 70000);   // 10000 x 3 + 20000 x 2

        OrderResponse cancelled = orderPaymentService.cancelOrder(member.getId(), created.orderId(), "단순 변심");

        assertThat(cancelled.status()).isEqualTo("CANCELLED");
        assertThat(javaBook.getStockQuantity()).isEqualTo(10);
        assertThat(springBook.getStockQuantity()).isEqualTo(5);

        List<CartItemResponse> cartItems = cartService.getCart(member.getId()).getItems();
        assertThat(cartItems).hasSize(2);
        assertThat(cartItems)
                .extracting(CartItemResponse::getBookId, CartItemResponse::getQuantity)
                .containsExactlyInAnyOrder(
                        tuple(javaBook.getId(), 3),
                        tuple(springBook.getId(), 2));
    }

    // =====================================================================
    // 3. 결제 기록 조회
    // =====================================================================

    @Test
    @DisplayName("결제 기록: 결제 전 0원 → 결제 후 결제 금액·배송 대기 → 취소 후 환불 금액")
    void paymentInfo_followsOrderStatus() {
        Book book = saveBook(15000, 10);
        Long orderId = order(member.getId(), book.getId(), 2).orderId();

        PaymentInfoResponse before = orderPaymentService.getPaymentInfo(member.getId(), orderId);
        assertThat(before.status()).isEqualTo("PENDING_PAYMENT");
        assertThat(before.deliveryStatus()).isNull();
        assertThat(before.paidAmount()).isZero();
        assertThat(before.refundAmount()).isZero();
        assertThat(before.paidAt()).isNull();

        orderPaymentService.payOrder(member.getId(), orderId, 30000);
        PaymentInfoResponse paid = orderPaymentService.getPaymentInfo(member.getId(), orderId);
        assertThat(paid.status()).isEqualTo("PAID");
        assertThat(paid.deliveryStatus()).isEqualTo("READY");
        assertThat(paid.paidAmount()).isEqualTo(30000);
        assertThat(paid.refundAmount()).isZero();
        assertThat(paid.paidAt()).isNotNull();

        orderPaymentService.cancelOrder(member.getId(), orderId);
        PaymentInfoResponse cancelled = orderPaymentService.getPaymentInfo(member.getId(), orderId);
        assertThat(cancelled.status()).isEqualTo("CANCELLED");
        assertThat(cancelled.paidAmount()).isEqualTo(30000);
        assertThat(cancelled.refundAmount()).isEqualTo(30000);
    }

    @Test
    @DisplayName("결제 기록: 자동 취소된 주문은 취소 사유로 구분할 수 있고, 결제·환불 금액은 0원이다")
    void paymentInfo_autoCancelled() {
        Book book = saveBook(15000, 10);
        Long orderId = order(member.getId(), book.getId(), 2).orderId();
        assertThat(orderPaymentService.getPaymentInfo(member.getId(), orderId).cancelReason()).isNull();

        orderPaymentService.cancelIfPaymentExpired(orderId, LocalDateTime.now().plusMinutes(1));

        PaymentInfoResponse cancelled = orderPaymentService.getPaymentInfo(member.getId(), orderId);
        assertThat(cancelled.status()).isEqualTo("CANCELLED");
        assertThat(cancelled.cancelReason()).isEqualTo("결제 시간 초과로 자동 취소");
        assertThat(cancelled.paidAmount()).isZero();
        assertThat(cancelled.refundAmount()).isZero();
    }

    @Test
    @DisplayName("없는 주문의 결제 기록을 조회하면 ORDER_NOT_FOUND")
    void paymentInfo_orderNotFound() {
        CustomException e = assertThrows(CustomException.class,
                () -> orderPaymentService.getPaymentInfo(member.getId(), 999999L));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.ORDER_NOT_FOUND);
    }

    @Test
    @DisplayName("남의 주문의 결제 기록을 조회하면 FORBIDDEN")
    void paymentInfo_othersOrder() {
        Book book = saveBook(10000, 10);
        Long orderId = order(otherMember.getId(), book.getId(), 1).orderId();

        CustomException e = assertThrows(CustomException.class,
                () -> orderPaymentService.getPaymentInfo(member.getId(), orderId));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
    }
}
