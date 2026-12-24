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
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 주문 롤백 테스트: 교재 2종 주문에서 두 번째 교재가 실패하면, 먼저 줄어든 첫 번째 교재의 재고도 돌아오는지 확인해요.
 *
 * ⚠️ @Transactional 을 붙이지 않아요.
 *    붙이면 테스트와 주문이 한 트랜잭션으로 묶여서, 주문만 따로 되돌아가는 것을 확인할 수 없어요.
 */
@SpringBootTest
class OrderRollbackTest {

    private static final int FIRST_STOCK = 10;
    private static final int SECOND_STOCK = 1;

    @Autowired
    private OrderService orderService;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Long memberId;
    private Long firstBookId;    // 번호가 작아서 재고가 먼저 줄어드는 교재
    private Long secondBookId;

    @BeforeEach
    void setUp() {
        memberId = memberRepository.save(Member.builder()
                .email("rollback@test.com")
                .password("pw")
                .name("롤백")
                .build()).getId();
        firstBookId = saveBook("재고 넉넉한 교재", FIRST_STOCK);
        secondBookId = saveBook("재고 부족한 교재", SECOND_STOCK);
    }

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("delete from order_items where order_id in "
                + "(select order_id from orders where member_id = ?)", memberId);
        jdbcTemplate.update("delete from orders where member_id = ?", memberId);
        bookRepository.deleteById(firstBookId);
        bookRepository.deleteById(secondBookId);
        memberRepository.deleteById(memberId);
    }

    @Test
    @DisplayName("두 번째 교재가 재고 부족이면 첫 번째 교재의 재고도 돌아오고 주문은 남지 않는다")
    void secondBookOutOfStock_rollsBackAll() {
        CustomException e = assertThrows(CustomException.class,
                () -> order(firstBookId, 3, secondBookId, SECOND_STOCK + 1));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.OUT_OF_STOCK);
        assertNothingChanged();
    }

    @Test
    @DisplayName("두 번째 교재가 없는 교재여도 첫 번째 교재의 재고가 돌아오고 주문은 남지 않는다")
    void secondBookNotFound_rollsBackAll() {
        CustomException e = assertThrows(CustomException.class,
                () -> order(firstBookId, 3, 999_999_999L, 1));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.BOOK_NOT_FOUND);
        assertNothingChanged();
    }

    @Test
    @DisplayName("(기준) 두 교재 모두 재고가 있으면 주문되고 재고가 각각 줄어든다")
    void bothAvailable_success() {
        order(firstBookId, 3, secondBookId, 1);

        assertThat(findStock(firstBookId)).isEqualTo(FIRST_STOCK - 3);
        assertThat(findStock(secondBookId)).isZero();
        assertThat(countOrders()).isEqualTo(1);
    }

    private void order(Long bookId1, int quantity1, Long bookId2, int quantity2) {
        orderService.createOrder(memberId, new OrderCreateRequest(List.of(
                new OrderItemRequest(bookId1, quantity1),
                new OrderItemRequest(bookId2, quantity2))));
    }

    private void assertNothingChanged() {
        assertThat(findStock(firstBookId)).as("첫 번째 교재 재고").isEqualTo(FIRST_STOCK);
        assertThat(findStock(secondBookId)).as("두 번째 교재 재고").isEqualTo(SECOND_STOCK);
        assertThat(countOrders()).as("남은 주문").isZero();
    }

    private Long saveBook(String title, int stock) {
        return bookRepository.save(new Book(title, "저자", "출판사", null,
                "IT", "설명", 10000, stock, null, null)).getId();
    }

    private int findStock(Long bookId) {
        return bookRepository.findById(bookId).orElseThrow().getStockQuantity();
    }

    private int countOrders() {
        Integer count = jdbcTemplate.queryForObject(
                "select count(*) from orders where member_id = ?", Integer.class, memberId);
        return count == null ? 0 : count;
    }
}
