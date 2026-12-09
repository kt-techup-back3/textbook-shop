package com.stacktion.textbook.book.service;

import java.sql.SQLException;
import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.stacktion.textbook.book.dto.BookCreateRequest;
import com.stacktion.textbook.book.dto.BookCreateResponse;
import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminBookService {

    private final BookRepository bookRepository;

    // 관리자 교재 등록
    @Transactional
    public BookCreateResponse createBook(BookCreateRequest request) {

        // 입력값 정규화
        String title = request.title().strip();
        String author = request.author().strip();
        String publisher = normalizeOptional(request.publisher());
        String isbn = normalizeOptional(request.isbn());
        String category = request.category().strip()
                .toUpperCase(Locale.ROOT);
        String description = normalizeOptional(request.description());
        String imageUrl = normalizeOptional(request.imageUrl());

        int price = request.price();
        int stockQuantity = request.stockQuantity();
        Book.Status status = request.status();

        // 재고와 판매 상태의 일관성 검증
        if ((status == Book.Status.ON_SALE && stockQuantity == 0)
                || (status == Book.Status.SOLD_OUT && stockQuantity > 0)) {
            throw new CustomException(ErrorCode.INVALID_STOCK_STATUS);
        }

        // ISBN 중복 확인
        if (isbn != null && bookRepository.existsByIsbn(isbn)) {
            throw new CustomException(ErrorCode.DUPLICATE_ISBN);
        }

        // 교재 엔티티 생성
        Book book = new Book(
                title,
                author,
                publisher,
                isbn,
                category,
                description,
                price,
                stockQuantity,
                imageUrl,
                status
        );

        try {
            // DB 제약조건 위반을 즉시 확인
            Book savedBook = bookRepository.saveAndFlush(book);

            return BookCreateResponse.from(savedBook);

        } catch (DataIntegrityViolationException e) {

            // 현재 books 테이블의 유일한 비-PK UNIQUE 제약은 ISBN
            if (isbn != null && isDuplicateKey(e)) {
                throw new CustomException(ErrorCode.DUPLICATE_ISBN);
            }

            // 기타 DB 무결성 오류는 그대로 전달
            throw e;
        }
    }

    // 선택 입력값 정규화
    private String normalizeOptional(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        return value.strip();
    }

    // MySQL 및 H2 중복 키 오류 확인
    private boolean isDuplicateKey(Throwable exception) {

        Throwable cause = exception;

        while (cause != null) {

            if (cause instanceof SQLException sqlException) {

                // MySQL 중복 키 오류
                if ("23000".equals(sqlException.getSQLState())
                        && sqlException.getErrorCode() == 1062) {
                    return true;
                }

                // H2 UNIQUE 제약조건 위반
                if ("23505".equals(sqlException.getSQLState())) {
                    return true;
                }
            }

            cause = cause.getCause();
        }

        return false;
    }
}