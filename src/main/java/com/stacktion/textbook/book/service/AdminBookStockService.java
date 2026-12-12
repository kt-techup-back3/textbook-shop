package com.stacktion.textbook.book.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.stacktion.textbook.book.dto.BookStockAddResponse;
import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminBookStockService {

    private final BookRepository bookRepository;

    // 관리자 교재 재고 추가
    @Transactional
    public BookStockAddResponse addStock(Long bookId, int quantity) {

        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new CustomException(ErrorCode.BOOK_NOT_FOUND));

        book.changeStock(book.getStockQuantity() + quantity);

        // 변경 감지 및 낙관적 락 충돌 즉시 확인
        bookRepository.flush();

        return BookStockAddResponse.from(book);
    }
}