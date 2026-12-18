package com.stacktion.textbook.order.service;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookLockRepository;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.book.repository.BookStockRepository;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.member.repository.MemberRepository;
import com.stacktion.textbook.order.dto.OrderCreateRequest;
import com.stacktion.textbook.order.dto.OrderItemRequest;
import com.stacktion.textbook.order.dto.OrderResponse;
import com.stacktion.textbook.order.entity.Order;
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
    private final BookRepository bookRepository;
    private final BookStockRepository bookStockRepository;

    // 교재 한 종류당 한 번에 주문할 수 있는 최대 수량 (장바구니 CartItem.MAX_QUANTITY_PER_BOOK 과 같은 기준)
    // cart 패키지를 직접 참조하지 않는 이유: 나중에 장바구니 → 주문 연결이 생기면 도메인 순환(ARCH-05)이 생길 수 있어서예요.
    static final int MAX_QUANTITY_PER_BOOK = 10;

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
     * 주문 생성 - ⚡ 조건부 UPDATE (비교용)
     * "판매 중이고 재고가 충분할 때만 줄여라"를 쿼리 한 번으로 처리해요.
     * 읽고 → 확인하고 → 쓰는 틈이 없어서, 미리 잠그지 않아도 초과 판매가 생기지 않아요.
     */
    @Transactional
    public OrderResponse createOrderWithConditionalUpdate(Long memberId, OrderCreateRequest request) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new CustomException(ErrorCode.MEMBER_NOT_FOUND));

        // 같은 교재가 여러 줄이면 수량을 합치고, 교재 ID 순서로 처리해요. (데드락 방지)
        Map<Long, Integer> quantities = mergeQuantities(request);

        Order order = Order.create(member);

        for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {
            Long bookId = entry.getKey();
            int quantity = entry.getValue();

            // 1) 조건이 맞을 때만 재고 차감 (바뀐 줄 수: 1 = 성공, 0 = 실패)
            int updated = bookStockRepository.decreaseStockIfEnough(
                    bookId, quantity, Book.Status.ON_SALE, Book.Status.SOLD_OUT);

            // 2) 실패했으면 이유를 확인해서 알맞은 에러를 던져요 (전체 주문은 롤백)
            if (updated == 0) {
                Book book = bookRepository.findById(bookId)
                        .orElseThrow(() -> new CustomException(ErrorCode.BOOK_NOT_FOUND));
                if (book.getStatus() == Book.Status.INACTIVE) {
                    throw new CustomException(ErrorCode.BOOK_NOT_ON_SALE);   // 판매중지 → 409
                }
                throw new CustomException(ErrorCode.OUT_OF_STOCK);           // 재고 부족 → 409
            }

            // 3) 성공했으면 주문 상품에 담아요 (가격 등은 방금 줄인 최신 교재 정보로)
            Book book = bookRepository.findById(bookId)
                    .orElseThrow(() -> new CustomException(ErrorCode.BOOK_NOT_FOUND));
            order.addItem(book, quantity);
        }

        orderRepository.save(order);
        return OrderResponse.from(order);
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
        Map<Long, Integer> quantities = mergeQuantities(request);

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

    /**
     * 같은 교재가 여러 줄이면 수량을 합치고, 교재 ID 순서로 정렬해요. (데드락 방지)
     * 합친 수량이 교재당 10권을 넘으면 400 (CART_QUANTITY_EXCEEDED)
     * 예) 같은 교재를 6권 + 5권 두 줄로 보내도 합계 11권이라 막혀요.
     * 예) 아주 큰 수량 두 줄(int 최댓값 + int 최댓값)도 합치기 전에 막혀요. (넘쳐서 음수가 되는 것 방지)
     */
    private Map<Long, Integer> mergeQuantities(OrderCreateRequest request) {
        Map<Long, Integer> quantities = new TreeMap<>();
        for (OrderItemRequest item : request.items()) {
            // 한 줄씩 먼저 검사해요. 아주 큰 수량끼리 더하면 int 범위를 넘쳐 음수가 될 수 있어서예요.
            if (item.quantity() > MAX_QUANTITY_PER_BOOK) {
                throw new CustomException(ErrorCode.CART_QUANTITY_EXCEEDED);
            }
            quantities.merge(item.bookId(), item.quantity(), Integer::sum);
        }
        // 합친 뒤에도 검사해요. (예: 6권 + 5권 = 11권)
        for (int quantity : quantities.values()) {
            if (quantity > MAX_QUANTITY_PER_BOOK) {
                throw new CustomException(ErrorCode.CART_QUANTITY_EXCEEDED);
            }
        }
        return quantities;
    }
}
