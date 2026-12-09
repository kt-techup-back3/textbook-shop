package com.stacktion.textbook.order.entity;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.global.entity.BaseTimeEntity;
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

    /** 결제 완료로 바꾸기 (상태 확인은 OrderPaymentService 에서 먼저 해요) */
    public void markPaid() {
        this.status = OrderStatus.PAID;
    }

    /** 주문 취소로 바꾸기 (상태 확인은 OrderPaymentService 에서 먼저 해요) */
    public void markCancelled() {
        this.status = OrderStatus.CANCELLED;
    }
}