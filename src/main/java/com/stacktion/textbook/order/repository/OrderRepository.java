package com.stacktion.textbook.order.repository;

import com.stacktion.textbook.order.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;

/** 주문 저장·조회 */
public interface OrderRepository extends JpaRepository<Order, Long> {
}