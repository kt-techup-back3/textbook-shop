package com.stacktion.textbook.cart.repository;

import com.stacktion.textbook.cart.entity.CartItem;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {
    Optional<CartItem> findByCartIdAndBookId(Long cartId, Long bookId);
    List<CartItem> findAllByCartId(Long cartId);

    /** 장바구니에 담긴 교재의 항목 번호만 찾기 (잠그지 않음) */
    @Query("select ci.id from CartItem ci where ci.cart.id = :cartId and ci.book.id = :bookId")
    Optional<Long> findIdByCartIdAndBookId(@Param("cartId") Long cartId, @Param("bookId") Long bookId);

    /** 항목 한 건을 잠그고 읽기 (수량을 더할 때 동시 요청의 수량이 사라지지 않게) */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select ci from CartItem ci where ci.id = :id")
    Optional<CartItem> findByIdForUpdate(@Param("id") Long id);
}
