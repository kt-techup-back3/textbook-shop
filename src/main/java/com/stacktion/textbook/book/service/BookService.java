package com.stacktion.textbook.book.service;

import java.util.Locale;
import java.util.Set;

import com.stacktion.textbook.book.dto.BookDetailResponse;
import com.stacktion.textbook.book.dto.BookPageResponse;
import com.stacktion.textbook.book.dto.BookSummaryResponse;
import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BookService {

    private final BookRepository bookRepository;

    private static final Set<String> ALLOWED_SORT_FIELDS =
            Set.of("price", "createdAt", "title");

    // 공개 교재 목록 조회
    public BookPageResponse getBooks(
            String keyword,
            String category,
            int page,
            int size,
            String sort) {

        validatePagination(page, size);

        String normalizedKeyword = normalize(keyword);
        String normalizedCategory = normalize(category);

        if (normalizedKeyword != null) {
            normalizedKeyword = escapeLike(normalizedKeyword);
        }

        if (normalizedCategory != null) {
            normalizedCategory =
                    normalizedCategory.toUpperCase(Locale.ROOT);
        }

        Pageable pageable = PageRequest.of(
                page,
                size,
                createSort(sort)
        );

        Page<Book> books = bookRepository.searchPublicBooks(
                normalizedKeyword,
                normalizedCategory,
                Book.Status.INACTIVE,
                pageable
        );

        return BookPageResponse.from(
                books.map(BookSummaryResponse::from)
        );
    }

    // 공개 교재 상세 조회
    public BookDetailResponse getBook(Long bookId) {

        Book book = bookRepository.findByIdAndStatusNot(
                bookId,
                Book.Status.INACTIVE
        ).orElseThrow(
                () -> new CustomException(ErrorCode.BOOK_NOT_FOUND)
        );

        return BookDetailResponse.from(book);
    }

    // 페이지 번호 및 크기 검증
    private void validatePagination(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }
    }

    // 정렬 조건 생성 및 검증
    private Sort createSort(String sort) {

        String normalizedSort = normalize(sort);

        if (normalizedSort == null) {
            normalizedSort = "createdAt,desc";
        }

        String[] parts = normalizedSort.split(",", -1);

        if (parts.length != 2) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        String property = parts[0].strip();
        String direction = parts[1].strip()
                .toLowerCase(Locale.ROOT);

        if (!ALLOWED_SORT_FIELDS.contains(property)) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        if (!direction.equals("asc") && !direction.equals("desc")) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        Sort.Direction sortDirection = direction.equals("asc")
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;

        return Sort.by(sortDirection, property)
                .and(Sort.by(Sort.Direction.ASC, "id"));
    }

    // 앞뒤 공백 제거 및 빈 문자열 정규화
    private String normalize(String value) {

        if (value == null) {
            return null;
        }

        String normalized = value.strip();

        return normalized.isEmpty() ? null : normalized;
    }

    // LIKE 검색 특수문자 이스케이프
    private String escapeLike(String keyword) {
        return keyword
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
    }
}