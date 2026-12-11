package com.stacktion.textbook.book.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.entity.Book.Status;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;

@ExtendWith(MockitoExtension.class)
class AdminBookStockServiceTest {

    @Mock
    private BookRepository bookRepository;

    @InjectMocks
    private AdminBookStockService adminBookStockService;

    // 테스트용 교재 생성
    private Book createBook(int stockQuantity, Book.Status status) {
        return new Book(
                "Java 프로그래밍 입문", "테스트 저자", "테스트 출판사",
                null, "BACKEND", "Java 기본 문법 학습",
                28000, stockQuantity, null,
                status
        );
    }

    // 1. 재고 추가 시 기존 재고에 수량을 더함
    @Test
    @DisplayName("재고 추가 시 기존 재고에 수량을 더함")
    void addsQuantityToStock() {

        // given
        Book book = createBook(10, Status.ON_SALE);

        when(bookRepository.findById(21L)).thenReturn(Optional.of(book));

        // when
        adminBookStockService.addStock(21L, 10);

        // then
        assertThat(book.getStockQuantity()).isEqualTo(20);
    }

    // 2. 품절 교재에 재고 추가 시 판매 중으로 변경
    @Test
    @DisplayName("품절 상태에서 재고 추가 시 판매 중으로 변경")
    void changesSoldOutToOnSale() {

        // given
        Book book = createBook(0, Status.SOLD_OUT);

        when(bookRepository.findById(21L)).thenReturn(Optional.of(book));

        // when
        adminBookStockService.addStock(21L, 10);

        // then
        assertThat(book.getStatus()).isEqualTo(Status.ON_SALE);

    }

    // 3. 없는 교재는 BOOK_NOT_FOUND 예외
    @Test
    @DisplayName("없는 교재는 BOOK_NOT_FOUND 예외")
    void throwsWhenBookNotFound() {

        // given
        when(bookRepository.findById(21L)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> adminBookStockService.addStock(21L, 10))
                .isInstanceOfSatisfying(
                        CustomException.class,
                        exception -> assertThat(exception.getErrorCode())
                                .isEqualTo(ErrorCode.BOOK_NOT_FOUND)
        );
    }

    // 4. 판매 중지 교재는 재고를 추가해도 판매 중지 유지
    @Test
    @DisplayName("판매 중지 교재는 재고를 추가해도 판매 중지 유지")
    void keepsInactiveStatus() {

        // given
        Book book = createBook(0, Status.INACTIVE);

        when(bookRepository.findById(21L)).thenReturn(Optional.of(book));

        // when
        adminBookStockService.addStock(21L, 10);

        // then
        assertThat(book.getStatus()).isEqualTo(Status.INACTIVE);    // 판매 중지 유지 확인
        assertThat(book.getStockQuantity()).isEqualTo(10);          // 재고 추가 확인
    }

    // 5. 재고 추가 후 flush 호출
    @Test
    @DisplayName("재고 추가 후 flush 호출")
    void flushesAfterAddingStock() {

        // given
        Book book = createBook(10, Status.ON_SALE);

        when(bookRepository.findById(21L)).thenReturn(Optional.of(book));

        // when
        adminBookStockService.addStock(21L, 10);

        // then
        assertThat(book.getStockQuantity()).isEqualTo(20);

        verify(bookRepository).flush();
    }

    // 6. 동시 수정 충돌 예외는 그대로 전달
    @Test
    @DisplayName("동시 수정 충돌 예외는 그대로 전달")
    void propagatesConcurrentUpdateException() {

        // given
        Book book = createBook(10, Status.ON_SALE);
        when(bookRepository.findById(21L)).thenReturn(Optional.of(book));
        doThrow(new ObjectOptimisticLockingFailureException(Book.class, 21L))
                .when(bookRepository).flush();

        // when & then
        assertThatThrownBy(() -> adminBookStockService.addStock(21L, 10))
                    .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }

}