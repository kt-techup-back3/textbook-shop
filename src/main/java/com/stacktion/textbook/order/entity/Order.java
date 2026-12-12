package com.stacktion.textbook.order.entity;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.global.entity.BaseTimeEntity;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.member.entity.Member;
import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 주문 (주문서 한 장)
 * 한 주문 안에 여러 교재(OrderItem)가 들어갈 수 있어요.
 */
@Entity
@Table(name = "orders")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Order extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "order_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private OrderStatus status;

    @Column(name = "total_price", nullable = false)
    private int totalPrice;

    // 주문 취소 사유 (취소할 때만 채워짐, 예: "단순 변심", "기타: 다른 교재로 바꿀게요")
    @Column(name = "cancel_reason", length = 200)
    private String cancelReason;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> orderItems = new ArrayList<>();

    /** 새 주문 만들기 (처음 상태는 결제대기) */
    public static Order create(Member member) {
        Order order = new Order();
        order.member = member;
        order.status = OrderStatus.PENDING_PAYMENT;
        return order;
    }

    /** 주문에 교재 추가 + 총 금액 계산 */
    public void addItem(Book book, int quantity) {
        OrderItem item = OrderItem.create(this, book, quantity);
        this.orderItems.add(item);
        this.totalPrice += item.getOrderPrice() * quantity;
    }

    /**
     * 결제 완료로 바꾸기
     * 결제대기(PENDING_PAYMENT) 주문만 결제할 수 있어요.
     * 이미 결제했거나 취소된 주문이면 409 (INVALID_ORDER_STATUS)
     */
    public void markPaid() {
        if (this.status != OrderStatus.PENDING_PAYMENT) {
            throw new CustomException(ErrorCode.INVALID_ORDER_STATUS);
        }
        this.status = OrderStatus.PAID;
    }

    /**
     * 주문 취소로 바꾸기
     * 이미 취소된 주문이면 409 (INVALID_ORDER_STATUS)
     * → 어디서 부르든 두 번 취소(재고 두 번 복구)를 막아요.
     */
    public void markCancelled() {
        markCancelled(null);
    }

    /**
     * 주문 취소로 바꾸면서 취소 사유도 남기기
     * 사유가 비어 있으면 null 로 둬요.
     */
    public void markCancelled(String reason) {
        if (this.status == OrderStatus.CANCELLED) {
            throw new CustomException(ErrorCode.INVALID_ORDER_STATUS);
        }
        this.status = OrderStatus.CANCELLED;
        this.cancelReason = (reason == null || reason.isBlank()) ? null : reason.trim();
    }
}