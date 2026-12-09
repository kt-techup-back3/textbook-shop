package com.stacktion.textbook.order.repository;

import com.stacktion.textbook.book.entity.Book;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * 주문할 때 재고를 안전하게 줄이기 위한 "락 걸린 교재 조회"
 *
 * PESSIMISTIC_WRITE = 비관적 락
 * → 내가 이 교재 재고를 읽고 바꾸는 동안, 다른 주문은 줄 서서 기다려요.
 * → 그래서 100명이 동시에 주문해도 재고가 꼬이지 않아요.
 *
 * (교재 담당 BookRepository는 건드리지 않으려고 주문 쪽에 따로 만들었어요)
 */
public interface BookLockRepository extends Repository<Book, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Book b where b.id = :id")
    Optional<Book> findByIdForUpdate(@Param("id") Long id);

    /** 낙관적 락: 잠그지 않고 읽고, 저장할 때 버전 번호가 바뀌었는지 확인 */
    @Lock(LockModeType.OPTIMISTIC)
    @Query("select b from Book b where b.id = :id")
    Optional<Book> findByIdWithOptimisticLock(@Param("id") Long id);
}
