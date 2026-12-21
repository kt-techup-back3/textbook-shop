package com.stacktion.textbook.order.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.cart.dto.CartAddRequest;
import com.stacktion.textbook.cart.dto.CartItemResponse;
import com.stacktion.textbook.cart.entity.CartItem;
import com.stacktion.textbook.cart.repository.CartItemRepository;
import com.stacktion.textbook.cart.repository.CartRepository;
import com.stacktion.textbook.cart.service.CartService;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.member.repository.MemberRepository;
import com.stacktion.textbook.order.dto.OrderCreateRequest;
import com.stacktion.textbook.order.dto.OrderItemRequest;
import com.stacktion.textbook.order.dto.OrderResponse;
import com.stacktion.textbook.order.repository.OrderRepository;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 장바구니 → 주문 → 결제 → 취소 → 장바구니 복원까지 실제 DB로 한 번에 이어서 확인합니다.
 * (장바구니와 주문을 함께 쓰므로 ArchUnit 규칙상 order 쪽 테스트에 둡니다)
 */
@SpringBootTest(properties = "spring.jpa.show-sql=false")
class CartOrderFlowTest {

    @Autowired
    private CartService cartService;

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderPaymentService orderPaymentService;

    @Autowired
    private OrderRepository orderRepository;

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
    private final List<Long> orderIds = new ArrayList<>();

    /** 재고 20권, 10,000원 교재 */
    @BeforeEach
    void setUp() {
        memberId = memberRepository.save(Member.builder()
                .email("cart-order-flow@test.com")
                .password("pw")
                .name("연계흐름")
                .build()).getId();
        bookId = bookRepository.save(new Book("연계 흐름 교재", "저자", "출판사", null,
                "IT", "설명", 10000, 20, null, null)).getId();
    }

    @AfterEach
    void cleanUp() {
        cartRepository.findByMemberId(memberId).ifPresent(cart -> {
            cartItemRepository.deleteAll(cartItemRepository.findAllByCartId(cart.getId()));
            cartRepository.delete(cart);
        });
        orderRepository.deleteAllById(orderIds);
        bookRepository.deleteById(bookId);
        memberRepository.deleteById(memberId);
    }

    @Test
    @DisplayName("담기 → 주문서 → 주문 → 결제(장바구니 비움) → 취소(재고·장바구니 복원)")
    void cartToOrderToCancel() {
        // 1. 장바구니에 3권 담기
        Long cartItemId = cartService.addCartItem(memberId, addRequest(bookId, 3));

        // 2. 주문서 확인 (내 장바구니 항목, 구매 가능)
        List<CartItemResponse> checkout = cartService.prepareCheckout(memberId, List.of(cartItemId));
        assertThat(checkout).hasSize(1);
        assertThat(checkout.get(0).getQuantity()).isEqualTo(3);
        assertThat(checkout.get(0).isAvailable()).isTrue();

        // 3. 주문 생성 → 재고 20 → 17
        OrderResponse order = orderService.createOrder(memberId, new OrderCreateRequest(
                List.of(new OrderItemRequest(checkout.get(0).getBookId(), checkout.get(0).getQuantity()))));
        orderIds.add(order.orderId());
        assertThat(order.totalPrice()).isEqualTo(30000);
        assertThat(stock()).isEqualTo(17);

        // 4. 결제 → 장바구니에서 해당 교재가 빠짐
        orderPaymentService.payOrder(memberId, order.orderId(), order.totalPrice());
        assertThat(cartItems()).isEmpty();

        // 5. 취소 → 재고 17 → 20, 장바구니에 3권 다시 담김
        OrderResponse cancelled = orderPaymentService.cancelOrder(memberId, order.orderId(), "단순 변심");
        assertThat(cancelled.status()).isEqualTo("CANCELLED");
        assertThat(stock()).isEqualTo(20);
        assertThat(cartItems()).hasSize(1);
        assertThat(cartItems().get(0).getQuantity()).isEqualTo(3);
    }

    @Test
    @DisplayName("교재당 10권 상한: 11권 담기는 막히고, 취소 복원도 10권까지만 담긴다")
    void maxTenPerBook() {
        // 한 번에 11권 담기 → CART_QUANTITY_EXCEEDED
        assertThatThrownBy(() -> cartService.addCartItem(memberId, addRequest(bookId, 11)))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.CART_QUANTITY_EXCEEDED);

        // 5권 주문·결제 (장바구니는 비어 있음)
        OrderResponse order = orderService.createOrder(memberId,
                new OrderCreateRequest(List.of(new OrderItemRequest(bookId, 5))));
        orderIds.add(order.orderId());
        orderPaymentService.payOrder(memberId, order.orderId(), order.totalPrice());

        // 그 사이 같은 교재를 8권 담아 둠
        cartService.addCartItem(memberId, addRequest(bookId, 8));

        // 취소 → 8 + 5 = 13 이지만 10권까지만
        orderPaymentService.cancelOrder(memberId, order.orderId(), "상한 확인");
        assertThat(cartItems()).hasSize(1);
        assertThat(cartItems().get(0).getQuantity()).isEqualTo(CartItem.MAX_QUANTITY_PER_BOOK);
        assertThat(stock()).isEqualTo(20);
    }

    private int stock() {
        return bookRepository.findById(bookId).orElseThrow().getStockQuantity();
    }

    private List<CartItem> cartItems() {
        return cartRepository.findByMemberId(memberId)
                .map(cart -> cartItemRepository.findAllByCartId(cart.getId()))
                .orElse(List.of());
    }

    private CartAddRequest addRequest(Long bookId, int quantity) {
        CartAddRequest request = new CartAddRequest();
        ReflectionTestUtils.setField(request, "bookId", bookId);
        ReflectionTestUtils.setField(request, "quantity", quantity);
        return request;
    }
}
