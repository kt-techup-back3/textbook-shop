package com.stacktion.textbook.book.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BookTest {

    // 테스트용 교재 생성
    private Book createBook(int price, int stockQuantity,
                            String isbn, Book.Status status) {
        return new Book(
                "Java 프로그래밍 입문",
                "테스트 저자",
                "테스트 출판사",
                isbn,
                "BACKEND",
                "Java 기초 학습 교재",
                price,
                stockQuantity,
                null,
                status
        );
    }

    @Test
    void 정상_교재_생성() {
        Book book = createBook(28000, 10, null, null);

        assertEquals("Java 프로그래밍 입문", book.getTitle());
        assertEquals(28000, book.getPrice());
        assertEquals(10, book.getStockQuantity());
        assertEquals(Book.Status.ON_SALE, book.getStatus());
    }

    @Test
    void 음수_가격_입력_실패() {
        assertThrows(IllegalArgumentException.class,
                () -> createBook(-1000, 10, null, null));
    }

    @Test
    void 음수_재고_입력_실패() {
        assertThrows(IllegalArgumentException.class,
                () -> createBook(28000, -1, null, null));
    }

    @Test
    void 재고가_없으면_품절_상태로_생성() {
        Book book = createBook(28000, 0, null, null);

        assertEquals(Book.Status.SOLD_OUT, book.getStatus());
    }

    @Test
    void 재고_소진_시_품절_전환() {
        Book book = createBook(28000, 10, null, null);

        book.changeStock(0);

        assertEquals(0, book.getStockQuantity());
        assertEquals(Book.Status.SOLD_OUT, book.getStatus());
    }

    @Test
    void 재입고_시_판매_상태_전환() {
        Book book = createBook(28000, 0, null, null);

        book.changeStock(5);

        assertEquals(5, book.getStockQuantity());
        assertEquals(Book.Status.ON_SALE, book.getStatus());
    }

    @Test
    void 판매_중지_교재는_재고_변경_후에도_상태_유지() {
        Book book = createBook(28000, 10, null, null);

        book.deactivate();
        book.changeStock(20);

        assertEquals(20, book.getStockQuantity());
        assertEquals(Book.Status.INACTIVE, book.getStatus());
    }

    @Test
    void 재고_없이_판매_중_상태로_생성_실패() {
        assertThrows(IllegalArgumentException.class,
                () -> createBook(
                        28000, 0, null, Book.Status.ON_SALE));
    }

    @Test
    void 재고가_있는데_품절_상태로_생성_실패() {
        assertThrows(IllegalArgumentException.class,
                () -> createBook(
                        28000, 10, null, Book.Status.SOLD_OUT));
    }

    @Test
    void 빈_ISBN은_NULL로_변환() {
        Book book = createBook(28000, 10, "", null);

        assertNull(book.getIsbn());
    }

    @Test
    void 음수_재고로_변경_실패() {
        Book book = createBook(28000, 10, null, null);

        assertThrows(IllegalArgumentException.class,
                () -> book.changeStock(-1));

        assertEquals(10, book.getStockQuantity());
        assertEquals(Book.Status.ON_SALE, book.getStatus());
    }
}