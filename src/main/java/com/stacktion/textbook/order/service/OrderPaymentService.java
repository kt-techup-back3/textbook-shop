package com.stacktion.textbook.order.service;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookLockRepository;
import com.stacktion.textbook.cart.service.CartService;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.order.dto.OrderResponse;
import com.stacktion.textbook.order.dto.PaymentInfoResponse;
import com.stacktion.textbook.order.entity.Order;
import com.stacktion.textbook.order.entity.OrderItem;
import com.stacktion.textbook.order.entity.OrderStatus;
import com.stacktion.textbook.order.repository.OrderLockRepository;
import com.stacktion.textbook.order.repository.OrderRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 모의 결제 · 주문 취소
 *
 * 전체 흐름
 *   주문 생성 (OrderService, 재고 차감)  → 결제대기(PENDING_PAYMENT)
 *     → 모의 결제 (여기)                 → 결제완료(PAID), 산 교재는 장바구니에서 지움
 *     → 주문 취소 (여기)                 → 주문취소(CANCELLED), 뺐던 재고를 되돌림
 *
 * 주문 생성·재고 차감·락은 OrderService 담당이라 여기서는 고치지 않고,
 * 취소할 때 재고를 되돌릴 때만 같은 BookLockRepository(비관적 락)를 빌려 써요.
 *
 * 결제·취소는 주문을 잠그고(OrderLockRepository) 시작해서,
 * 같은 주문에 요청이 동시에 여러 번 와도 한 번만 처리돼요. (중복 결제·중복 재고 복구 방지)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderPaymentService {

    /** 자동 취소된 주문에 남는 취소 사유 (주문 내역에 그대로 보여줄 수 있어요) */
    public static final String AUTO_CANCEL_REASON = "결제 시간 초과로 자동 취소";

    private final OrderLockRepository orderLockRepository;
    private final BookLockRepository bookLockRepository;
    private final CartService cartService;
    private final OrderRepository orderRepository;

    // =====================================================================
    // 1. 모의 결제
    //    - 0원·음수 금액은 400 (INVALID_INPUT), 요청 DTO 의 @Positive 와 같은 규칙
    //    - 결제대기 상태에서만 할 수 있다
    //    - 보낸 금액이 주문 총 금액과 같으면 성공, 다르면 402 + 서버 로그에 기대·요청 금액
    //    - 성공하면 산 교재를 장바구니에서 지운다
    // =====================================================================
    @Transactional
    public OrderResponse payOrder(Long memberId, Long orderId, int amount) {
        // (0) 0원·음수는 주문을 읽기 전에 막는다 (컨트롤러를 거치지 않고 불러도 같은 규칙)
        if (amount <= 0) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        // (1) 내 주문인지 확인
        Order order = findMyOrder(memberId, orderId);

        // (2) 결제대기가 아니면 결제할 수 없다 (이미 결제했거나 취소된 주문)
        //     markPaid() 안에서도 한 번 더 막지만, 금액 확인(402)보다 먼저 409 를 주려고 여기서 먼저 확인
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new CustomException(ErrorCode.INVALID_ORDER_STATUS);
        }

        // (3) 모의 결제: 금액이 다르면 실패 (상태는 결제대기 그대로)
        if (amount != order.getTotalPrice()) {
            log.warn("결제 금액 불일치: orderId={}, 기대 금액={}, 요청 금액={}",
                    orderId, order.getTotalPrice(), amount);
            throw new CustomException(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
        }

        // (4) 결제완료로 바꾸기 (변경 감지로 DB에 자동 반영)
        order.markPaid();

        // (5) 산 교재를 장바구니에서 지우기 (장바구니 6번 기능을 그대로 사용)
        List<Long> boughtBookIds = new ArrayList<>();
        for (OrderItem orderItem : order.getOrderItems()) {
            boughtBookIds.add(orderItem.getBook().getId());
        }
        cartService.clearCartItemsAfterPayment(memberId, boughtBookIds);

        return OrderResponse.from(order);
    }

    // =====================================================================
    // 2. 주문 취소
    //    - 결제대기 / 결제완료 주문 모두 취소할 수 있다 (결제완료면 모의 환불로 본다)
    //    - 이미 취소된 주문은 다시 취소할 수 없다 (재고가 두 번 늘어나는 것 방지)
    //    - 뺐던 재고를 되돌린다
    //    - 결제완료 주문을 취소하면 교재를 장바구니에 다시 담는다
    //      (결제대기 주문은 결제 전이라 장바구니에서 지워진 적이 없으므로 다시 담지 않는다)
    //    - 취소 사유를 남긴다 (없으면 null)
    // =====================================================================
    @Transactional
    public OrderResponse cancelOrder(Long memberId, Long orderId) {
        return cancelOrder(memberId, orderId, null);
    }

    @Transactional
    public OrderResponse cancelOrder(Long memberId, Long orderId, String reason) {
        // (1) 내 주문인지 확인
        Order order = findMyOrder(memberId, orderId);

        // (2) 이미 취소됐거나 배송이 시작된(배송 중·배송 완료) 주문이면 에러
        //     markCancelled() 안에서도 한 번 더 막지만, 재고를 되돌리기 전에 멈추려고 여기서 먼저 확인
        if (order.getStatus() == OrderStatus.CANCELLED || order.isShippingStarted()) {
            throw new CustomException(ErrorCode.INVALID_ORDER_STATUS);
        }

        // (3) 주문 생성 때와 같은 순서(교재 ID 작은 순)로 잠그기 위해 정렬 (데드락 방지)
        List<OrderItem> orderItems = new ArrayList<>(order.getOrderItems());
        orderItems.sort(Comparator.comparing(orderItem -> orderItem.getBook().getId()));

        // (4) 교재마다 잠그고 재고 되돌리기
        //     (재고가 0 → 1 이상이 되면 SOLD_OUT 이 ON_SALE 로 자동으로 돌아감. 판매중지 교재는 그대로)
        for (OrderItem orderItem : orderItems) {
            Book book = bookLockRepository.findByIdForUpdate(orderItem.getBook().getId())
                    .orElseThrow(() -> new CustomException(ErrorCode.BOOK_NOT_FOUND));
            book.changeStock(book.getStockQuantity() + orderItem.getQuantity());
        }

        // (5) 결제완료 주문이었는지 기억해 두기 (상태를 바꾸기 전에)
        boolean wasPaid = order.getStatus() == OrderStatus.PAID;

        // (6) 취소 상태로 바꾸고 사유 남기기
        order.markCancelled(reason);

        // (7) 결제완료 주문이었으면 교재를 장바구니에 다시 담기
        if (wasPaid) {
            Map<Long, Integer> bookQuantities = new LinkedHashMap<>();
            for (OrderItem orderItem : orderItems) {
                bookQuantities.merge(orderItem.getBook().getId(), orderItem.getQuantity(), Integer::sum);
            }
            cartService.restoreCartItemsAfterCancel(memberId, bookQuantities);
        }

        return OrderResponse.from(order);
    }

    // =====================================================================
    // 3. 결제 시간이 지난 주문 한 건 자동 취소 (OrderAutoCancelService 가 불러요)
    //    - 주문을 잠근 뒤 "아직 결제대기인지" 다시 확인한다
    //      → 그사이 결제됐거나 이미 취소된 주문은 건드리지 않는다 (결제와 자동 취소는 둘 중 하나만 성공)
    //    - 취소와 재고 복구는 위의 주문 취소를 그대로 사용한다
    //    - 취소했으면 true, 취소할 대상이 아니면 false
    // =====================================================================
    @Transactional
    public boolean cancelIfPaymentExpired(Long orderId, LocalDateTime deadline) {
        Order order = orderLockRepository.findByIdForUpdate(orderId).orElse(null);

        if (order == null
                || order.getStatus() != OrderStatus.PENDING_PAYMENT
                || !order.getCreatedAt().isBefore(deadline)) {
            return false;
        }

        cancelOrder(order.getMember().getId(), orderId, AUTO_CANCEL_REASON);
        return true;
    }

    // =====================================================================
    // [결제 기록 조회] 결제 금액 · 환불 금액 · 배송 상태
    //    - 읽기만 하므로 락을 잡지 않는다
    //    - 주문이 없으면 404, 다른 사람 주문이면 403
    // =====================================================================
    @Transactional(readOnly = true)
    public PaymentInfoResponse getPaymentInfo(Long memberId, Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new CustomException(ErrorCode.ORDER_NOT_FOUND));
        if (!order.getMember().getId().equals(memberId)) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }
        return PaymentInfoResponse.from(order);
    }

    // =====================================================================
    // [공통] 내 주문 찾기 (잠그면서 읽는다)
    //    - 같은 주문에 대한 다른 결제·취소 요청은 이 트랜잭션이 끝날 때까지 기다린다
    //    - 주문이 없으면 404 (ORDER_NOT_FOUND)
    //    - 다른 사람의 주문이면 403 (FORBIDDEN)
    // =====================================================================
    private Order findMyOrder(Long memberId, Long orderId) {
        Order order = orderLockRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new CustomException(ErrorCode.ORDER_NOT_FOUND));

        Long ownerId = order.getMember().getId();
        if (!ownerId.equals(memberId)) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }
        return order;
    }
}
