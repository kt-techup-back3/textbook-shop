package com.stacktion.textbook.book.repository;

import java.util.Optional;

import com.stacktion.textbook.book.entity.Book;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookRepository extends JpaRepository<Book, Long> {

    // 공개 교재 목록 조회 및 키워드·카테고리 검색
    @Query("""
            SELECT b FROM Book b
            WHERE b.status <> :excludedStatus
            AND (
                :keyword IS NULL
                OR LOWER(b.title) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '!'
                OR LOWER(b.author) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '!'
                OR LOWER(b.description) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '!'
            )
            AND (
                :category IS NULL
                OR b.category = :category
            )
            """)
    Page<Book> searchPublicBooks(
            @Param("keyword") String keyword,
            @Param("category") String category,
            @Param("excludedStatus") Book.Status excludedStatus,
            Pageable pageable
    );

    // 판매 중지 교재를 제외한 상세 조회
    Optional<Book> findByIdAndStatusNot(
            Long id,
            Book.Status status
    );

    // 교재 등록 시 ISBN 중복 확인
    boolean existsByIsbn(String isbn);

    // 교재 수정 시 자기 자신을 제외한 ISBN 중복 확인
    boolean existsByIsbnAndIdNot(String isbn, Long id);
}