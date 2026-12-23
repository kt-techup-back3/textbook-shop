package com.stacktion.textbook.order.repository;

import com.stacktion.textbook.order.entity.Order;
import com.stacktion.textbook.order.entity.OrderStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** 주문 저장·조회 */
public interface OrderRepository extends JpaRepository<Order, Long> {

    /** 회원별 주문 목록 조회 */
    Page<Order> findAllByMember_Id(
            Long memberId,
            Pageable pageable
    );

    /** 주문 상세 조회 - 주문 상품 및 교재 함께 조회 */
    @Query("""
            SELECT DISTINCT o
            FROM Order o
            LEFT JOIN FETCH o.orderItems i
            LEFT JOIN FETCH i.book
            WHERE o.id = :orderId
            """)
    Optional<Order> findDetailById(
            @Param("orderId") Long orderId
    );

    /** 기준 시각보다 먼저 만들어진 주문 번호 조회 (결제대기 자동 취소용, 오래된 주문부터) */
    @Query("""
            SELECT o.id
            FROM Order o
            WHERE o.status = :status
              AND o.createdAt < :deadline
            ORDER BY o.createdAt, o.id
            """)
    List<Long> findIdsByStatusCreatedBefore(
            @Param("status") OrderStatus status,
            @Param("deadline") LocalDateTime deadline
    );
}
