package com.stacktion.textbook.book.service;

import java.sql.SQLException;
import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.stacktion.textbook.book.dto.BookCreateRequest;
import com.stacktion.textbook.book.dto.BookCreateResponse;
import com.stacktion.textbook.book.dto.BookStatusUpdateRequest;
import com.stacktion.textbook.book.dto.BookStatusUpdateResponse;
import com.stacktion.textbook.book.dto.BookUpdateRequest;
import com.stacktion.textbook.book.dto.BookUpdateResponse;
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

    // 관리자 교재 수정
    @Transactional
    public BookUpdateResponse updateBook(
            Long bookId,
            BookUpdateRequest request) {

        // 수정 대상 교재 조회
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() ->
                        new CustomException(ErrorCode.BOOK_NOT_FOUND));

        // 요청에 포함된 필드만 수정하고 생략된 필드는 기존 값 유지
        String title = request.isTitleProvided()
                ? request.getTitle().strip()
                : book.getTitle();

        String author = request.isAuthorProvided()
                ? request.getAuthor().strip()
                : book.getAuthor();

        String publisher = request.isPublisherProvided()
                ? normalizeOptional(request.getPublisher())
                : book.getPublisher();

        String isbn = request.isIsbnProvided()
                ? normalizeOptional(request.getIsbn())
                : book.getIsbn();

        String category = request.isCategoryProvided()
                ? request.getCategory().strip().toUpperCase(Locale.ROOT)
                : book.getCategory();

        String description = request.isDescriptionProvided()
                ? normalizeOptional(request.getDescription())
                : book.getDescription();

        int price = request.isPriceProvided()
                ? request.getPrice()
                : book.getPrice();

        String imageUrl = request.isImageUrlProvided()
                ? normalizeOptional(request.getImageUrl())
                : book.getImageUrl();

        // ISBN 수정 요청이 있는 경우 자기 자신을 제외하고 중복 확인
        if (request.isIsbnProvided()
                && isbn != null
                && bookRepository.existsByIsbnAndIdNot(isbn, bookId)) {

            throw new CustomException(ErrorCode.DUPLICATE_ISBN);
        }

        // 교재 기본 정보 수정
        // 재고, 판매 상태 및 버전은 직접 변경하지 않음
        book.updateDetails(
                title,
                author,
                publisher,
                isbn,
                category,
                description,
                price,
                imageUrl
        );

        try {
            // 변경 감지 및 DB 제약조건 위반을 즉시 확인
            bookRepository.flush();

            return BookUpdateResponse.from(book);

        } catch (DataIntegrityViolationException e) {

            // 동시 요청에 의한 ISBN 중복 등록 방지
            if (request.isIsbnProvided()
                    && isbn != null
                    && isDuplicateKey(e)) {

                throw new CustomException(ErrorCode.DUPLICATE_ISBN);
            }

            // 기타 DB 무결성 오류는 그대로 전달
            throw e;
        }
    }

    // 관리자 교재 판매 상태 변경
    @Transactional
    public BookStatusUpdateResponse updateBookStatus(
            Long bookId,
            BookStatusUpdateRequest request) {

        Book.Status status = request.status();

        // 판매 중지 및 판매 재개만 직접 지정 가능
        // 품절 상태는 재고 수량에 따라 자동 관리
        if (status == null || status == Book.Status.SOLD_OUT) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        // 판매 상태 변경 대상 교재 조회
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() ->
                        new CustomException(ErrorCode.BOOK_NOT_FOUND));

        try {
            // 기존 엔티티의 상태 변경 규칙 재사용
            // 재고 수량은 변경하지 않음
            book.changeStatus(status);

        } catch (IllegalArgumentException e) {
            // 재고와 판매 상태 불일치
            throw new CustomException(ErrorCode.INVALID_STOCK_STATUS);
        }

        // 변경 감지 및 낙관적 락 충돌 즉시 확인
        bookRepository.flush();

        return BookStatusUpdateResponse.from(book);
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