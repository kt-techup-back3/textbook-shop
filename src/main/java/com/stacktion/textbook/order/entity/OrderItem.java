package com.stacktion.textbook.order.entity;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.global.entity.BaseTimeEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 주문 상품 (주문서의 한 줄: 어떤 교재를 몇 개, 얼마에 샀는지)
 * orderPrice = 주문 "당시" 가격. 나중에 교재 가격이 바뀌어도 주문 금액은 그대로예요.
 */
@Entity
@Table(name = "order_items")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OrderItem extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "order_item_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "order_price", nullable = false)
    private int orderPrice;

    static OrderItem create(Order order, Book book, int quantity) {
        OrderItem item = new OrderItem();
        item.order = order;
        item.book = book;
        item.quantity = quantity;
        item.orderPrice = book.getPrice();
        return item;
    }
}