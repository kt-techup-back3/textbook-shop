package com.stacktion.textbook.order.service;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.member.repository.MemberRepository;
import com.stacktion.textbook.order.dto.OrderCreateRequest;
import com.stacktion.textbook.order.dto.OrderItemRequest;
import com.stacktion.textbook.order.dto.OrderResponse;
import com.stacktion.textbook.order.entity.Order;
import com.stacktion.textbook.order.repository.BookLockRepository;
import com.stacktion.textbook.order.repository.OrderRepository;
import java.util.Map;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final BookLockRepository bookLockRepository;
    private final MemberRepository memberRepository;

    /**
     * 주문 생성 + 재고 차감 (하나의 트랜잭션)
     * - 중간에 하나라도 실패하면(재고 부족 등) 전부 취소(롤백)돼요.
     */
    @Transactional
    public OrderResponse createOrder(Long memberId, OrderCreateRequest request) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new CustomException(ErrorCode.MEMBER_NOT_FOUND));

        // 같은 교재가 여러 줄이면 수량을 합치고, 교재 ID 순서로 정렬해요.
        // (순서를 맞춰야 두 주문이 서로의 락을 기다리는 '데드락'을 막을 수 있어요)
        Map<Long, Integer> quantities = new TreeMap<>();
        for (OrderItemRequest item : request.items()) {
            quantities.merge(item.bookId(), item.quantity(), Integer::sum);
        }

        Order order = Order.create(member);

        for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {
            int quantity = entry.getValue();

            // 🔒 비관적 락: 이 교재 재고는 내 주문이 끝날 때까지 다른 주문이 못 건드려요
            Book book = bookLockRepository.findByIdForUpdate(entry.getKey())
                    .orElseThrow(() -> new CustomException(ErrorCode.BOOK_NOT_FOUND));

            if (book.getStatus() == Book.Status.INACTIVE) {
                throw new CustomException(ErrorCode.BOOK_NOT_ON_SALE);   // 판매중지 → 409
            }
            if (book.getStockQuantity() < quantity) {
                throw new CustomException(ErrorCode.OUT_OF_STOCK);       // 재고 부족 → 409
            }

            // 재고 차감 (0이 되면 Book이 알아서 SOLD_OUT으로 바꿔요)
            book.changeStock(book.getStockQuantity() - quantity);
            order.addItem(book, quantity);
        }

        orderRepository.save(order);
        return OrderResponse.from(order);
    }
}