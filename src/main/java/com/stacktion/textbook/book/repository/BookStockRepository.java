package com.stacktion.textbook.book.repository;

import com.stacktion.textbook.book.entity.Book;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * 조건부 UPDATE로 재고 차감 (락 방식 비교용)
 * "판매 중이고, 재고가 충분할 때만" 쿼리 한 번으로 재고를 줄여요.
 * - 반환값 1: 차감 성공 / 0: 재고 부족 또는 판매 중 아님
 */
public interface BookStockRepository extends Repository<Book, Long> {

    @Modifying(flushAutomatically = true)
    @Query("""
            update Book b
               set b.status = case when b.stockQuantity = :quantity then :soldOut else b.status end,
                   b.stockQuantity = b.stockQuantity - :quantity,
                   b.version = b.version + 1
             where b.id = :bookId
               and b.status = :onSale
               and b.stockQuantity >= :quantity
            """)
    int decreaseStockIfEnough(@Param("bookId") Long bookId,
                              @Param("quantity") int quantity,
                              @Param("onSale") Book.Status onSale,
                              @Param("soldOut") Book.Status soldOut);
}