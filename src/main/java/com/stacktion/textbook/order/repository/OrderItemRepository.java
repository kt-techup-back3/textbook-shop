package com.stacktion.textbook.order.repository;

import com.stacktion.textbook.order.entity.OrderItem;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/**
 * 주문 상품 조회 전용 Repository
 */
public interface OrderItemRepository
        extends Repository<OrderItem, Long> {

    // 주문 상품과 주문, 회원, 교재 정보 함께 조회
    @Query("""
            SELECT oi FROM OrderItem oi
            JOIN FETCH oi.order o
            JOIN FETCH o.member
            JOIN FETCH oi.book
            WHERE oi.id = :orderItemId
            """)
    Optional<OrderItem> findDetailById(
            @Param("orderItemId") Long orderItemId
    );
}
