package com.stacktion.textbook.order.repository;

import com.stacktion.textbook.order.entity.Order;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * 결제·취소할 때 "주문 한 건"을 잠그고 읽기 위한 조회
 *
 * 왜 필요할까?
 *   같은 주문에 "취소" 버튼이 동시에 두 번 눌리면(더블클릭, 네트워크 재전송 등)
 *   두 요청 모두 "아직 취소 안 됨"을 보고 통과해서 재고가 두 번 늘어날 수 있어요.
 *   주문을 잠그면 두 번째 요청은 첫 번째가 끝날 때까지 기다렸다가
 *   "이미 취소됨"을 보고 막혀요. (중복 결제도 같은 원리로 막아요)
 *
 * (주문 생성 담당 OrderRepository 는 건드리지 않으려고 따로 만들었어요)
 */
public interface OrderLockRepository extends Repository<Order, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") Long id);
}
