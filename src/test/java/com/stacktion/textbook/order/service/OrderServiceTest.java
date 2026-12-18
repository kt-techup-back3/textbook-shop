package com.stacktion.textbook.order.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.member.repository.MemberRepository;
import com.stacktion.textbook.order.dto.OrderCreateRequest;
import com.stacktion.textbook.order.dto.OrderItemRequest;
import com.stacktion.textbook.order.dto.OrderResponse;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/**
 * 주문 생성 + 재고 차감 테스트 (H2 메모리 DB 사용)
 */
@SpringBootTest
@Transactional
class OrderServiceTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private BookRepository bookRepository;

    private Member member;

    @BeforeEach
    void setUp() {
        member = memberRepository.save(Member.builder()
                .email("order@test.com")
                .password("pw")
                .name("주문자")
                .build());
    }

    /** 테스트용 교재 저장 (상태는 재고에 맞춰 자동 결정) */
    private Book saveBook(int price, int stock) {
        return bookRepository.save(new Book("자바 교재", "저자", "출판사", null,
                "IT", "설명", price, stock, null, null));
    }

    private OrderCreateRequest request(Long bookId, int quantity) {
        return new OrderCreateRequest(List.of(new OrderItemRequest(bookId, quantity)));
    }

    @Test
    @DisplayName("주문 성공: 재고가 줄고, 총 금액이 계산되고, 상태는 결제대기")
    void createOrder_success() {
        Book book = saveBook(15000, 10);

        OrderResponse response = orderService.createOrder(member.getId(), request(book.getId(), 3));

        assertThat(response.status()).isEqualTo("PENDING_PAYMENT");
        assertThat(response.totalPrice()).isEqualTo(45000);
        assertThat(book.getStockQuantity()).isEqualTo(7);
    }

    @Test
    @DisplayName("재고를 딱 맞게 다 사면 재고 0 + SOLD_OUT")
    void createOrder_soldOut() {
        Book book = saveBook(10000, 2);

        orderService.createOrder(member.getId(), request(book.getId(), 2));

        assertThat(book.getStockQuantity()).isEqualTo(0);
        assertThat(book.getStatus()).isEqualTo(Book.Status.SOLD_OUT);
    }

    @Test
    @DisplayName("재고보다 많이 주문하면 OUT_OF_STOCK, 재고는 그대로")
    void createOrder_outOfStock() {
        Book book = saveBook(10000, 2);

        CustomException e = assertThrows(CustomException.class,
                () -> orderService.createOrder(member.getId(), request(book.getId(), 3)));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.OUT_OF_STOCK);
        assertThat(book.getStockQuantity()).isEqualTo(2);
    }

    @Test
    @DisplayName("판매중지 교재를 주문하면 BOOK_NOT_ON_SALE")
    void createOrder_inactive() {
        Book book = saveBook(10000, 5);
        book.deactivate();

        CustomException e = assertThrows(CustomException.class,
                () -> orderService.createOrder(member.getId(), request(book.getId(), 1)));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.BOOK_NOT_ON_SALE);
    }

    @Test
    @DisplayName("없는 교재를 주문하면 BOOK_NOT_FOUND")
    void createOrder_bookNotFound() {
        CustomException e = assertThrows(CustomException.class,
                () -> orderService.createOrder(member.getId(), request(999999L, 1)));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.BOOK_NOT_FOUND);
    }

    @Test
    @DisplayName("한 교재를 10권까지는 주문할 수 있어요")
    void createOrder_maxQuantity() {
        Book book = saveBook(10000, 20);

        OrderResponse response = orderService.createOrder(member.getId(), request(book.getId(), 10));

        assertThat(response.status()).isEqualTo("PENDING_PAYMENT");
        assertThat(book.getStockQuantity()).isEqualTo(10);
    }

    @Test
    @DisplayName("한 교재를 11권 주문하면 CART_QUANTITY_EXCEEDED, 재고는 그대로")
    void createOrder_quantityExceeded() {
        Book book = saveBook(10000, 20);

        CustomException e = assertThrows(CustomException.class,
                () -> orderService.createOrder(member.getId(), request(book.getId(), 11)));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.CART_QUANTITY_EXCEEDED);
        assertThat(book.getStockQuantity()).isEqualTo(20);
    }

    @Test
    @DisplayName("같은 교재를 두 줄로 나눠도(6권 + 5권) 합계 11권이면 막혀요")
    void createOrder_quantityExceeded_merged() {
        Book book = saveBook(10000, 20);
        OrderCreateRequest split = new OrderCreateRequest(List.of(
                new OrderItemRequest(book.getId(), 6),
                new OrderItemRequest(book.getId(), 5)));

        CustomException e = assertThrows(CustomException.class,
                () -> orderService.createOrder(member.getId(), split));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.CART_QUANTITY_EXCEEDED);
        assertThat(book.getStockQuantity()).isEqualTo(20);
    }

    @Test
    @DisplayName("조건부 UPDATE 방식도 11권이면 똑같이 막혀요")
    void createOrderWithConditionalUpdate_quantityExceeded() {
        Book book = saveBook(10000, 20);

        CustomException e = assertThrows(CustomException.class,
                () -> orderService.createOrderWithConditionalUpdate(member.getId(), request(book.getId(), 11)));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.CART_QUANTITY_EXCEEDED);
    }

    @Test
    @DisplayName("아주 큰 수량 두 줄을 보내도(int 넘침) 막히고, 재고는 그대로")
    void createOrder_quantityOverflow() {
        Book book = saveBook(10000, 20);
        OrderCreateRequest huge = new OrderCreateRequest(List.of(
                new OrderItemRequest(book.getId(), Integer.MAX_VALUE),
                new OrderItemRequest(book.getId(), Integer.MAX_VALUE)));

        CustomException e = assertThrows(CustomException.class,
                () -> orderService.createOrder(member.getId(), huge));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.CART_QUANTITY_EXCEEDED);
        assertThat(book.getStockQuantity()).isEqualTo(20);
    }
}
