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
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;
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
     * 주문 생성 - 🔒 비관적 락 (실제 API에서 사용)
     * 재고를 읽는 순간 잠가서, 다른 주문은 줄 서서 기다려요.
     */
    @Transactional
    public OrderResponse createOrder(Long memberId, OrderCreateRequest request) {
        return placeOrder(memberId, request, bookLockRepository::findByIdForUpdate);
    }

    /**
     * 주문 생성 - 📝 낙관적 락 (비교용)
     * 잠그지 않고 진행하고, 저장할 때 버전이 바뀌었으면 실패해요.
     * → 실패하면 OptimisticOrderFacade가 다시 시도해요.
     */
    @Transactional
    public OrderResponse createOrderWithOptimisticLock(Long memberId, OrderCreateRequest request) {
        return placeOrder(memberId, request, bookLockRepository::findByIdWithOptimisticLock);
    }

    /**
     * 주문 생성 공통 로직 (교재를 "어떻게 조회할지"만 다르게 받아요)
     * - 중간에 하나라도 실패하면(재고 부족 등) 전부 취소(롤백)돼요.
     */
    private OrderResponse placeOrder(Long memberId, OrderCreateRequest request,
                                     Function<Long, Optional<Book>> bookFinder) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new CustomException(ErrorCode.MEMBER_NOT_FOUND));

        // 같은 교재가 여러 줄이면 수량을 합치고, 교재 ID 순서로 정렬해요. (데드락 방지)
        Map<Long, Integer> quantities = new TreeMap<>();
        for (OrderItemRequest item : request.items()) {
            quantities.merge(item.bookId(), item.quantity(), Integer::sum);
        }

        Order order = Order.create(member);

        for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {
            int quantity = entry.getValue();

            Book book = bookFinder.apply(entry.getKey())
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