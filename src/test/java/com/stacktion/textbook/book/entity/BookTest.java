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

    // ------------------------------------------------------------------
    // 교재 생성 및 재고·판매 상태 검증
    // ------------------------------------------------------------------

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

    // ------------------------------------------------------------------
    // 관리자 교재 기본 정보 수정
    // ------------------------------------------------------------------

    // 12. 교재 기본 정보 정상 수정
    @Test
    void 교재_기본_정보_정상_수정() {

        Book book = createBook(
                28000, 10, "9780000000019", null
        );

        book.updateDetails(
                "Spring Boot 실전 입문",
                "수정 저자",
                "수정 출판사",
                "9781234567897",
                "FRAMEWORK",
                "수정된 교재 설명",
                32000,
                "https://example.com/updated.jpg"
        );

        assertEquals(
                "Spring Boot 실전 입문", book.getTitle()
        );
        assertEquals("수정 저자", book.getAuthor());
        assertEquals("수정 출판사", book.getPublisher());
        assertEquals("9781234567897", book.getIsbn());
        assertEquals("FRAMEWORK", book.getCategory());
        assertEquals(
                "수정된 교재 설명", book.getDescription()
        );
        assertEquals(32000, book.getPrice());
        assertEquals(
                "https://example.com/updated.jpg",
                book.getImageUrl()
        );
    }

    // 13. 수정 대상이 아닌 정보 유지
    @Test
    void 기본_정보_수정_후_재고와_판매_상태와_버전_유지() {

        Book book = createBook(
                28000, 10, "9780000000019", null
        );

        long originalVersion = book.getVersion();

        book.updateDetails(
                "수정 교재",
                "수정 저자",
                null,
                null,
                "BACKEND",
                null,
                30000,
                null
        );

        assertEquals("수정 교재", book.getTitle());
        assertEquals(30000, book.getPrice());

        assertEquals(10, book.getStockQuantity());
        assertEquals(Book.Status.ON_SALE, book.getStatus());
        assertEquals(originalVersion, book.getVersion());
    }

    // 14. 판매 중지 교재 수정
    @Test
    void 판매_중지_교재도_기본_정보_수정_가능() {

        Book book = createBook(
                28000, 10, null, Book.Status.INACTIVE
        );

        book.updateDetails(
                "수정 교재",
                "수정 저자",
                null,
                null,
                "BACKEND",
                null,
                30000,
                null
        );

        assertEquals("수정 교재", book.getTitle());
        assertEquals(30000, book.getPrice());
        assertEquals(10, book.getStockQuantity());
        assertEquals(Book.Status.INACTIVE, book.getStatus());
    }

    // 15. 품절 교재 수정
    @Test
    void 품절_교재도_기본_정보_수정_가능() {

        Book book = createBook(
                28000, 0, null, Book.Status.SOLD_OUT
        );

        book.updateDetails(
                "수정 교재",
                "수정 저자",
                null,
                null,
                "BACKEND",
                null,
                30000,
                null
        );

        assertEquals("수정 교재", book.getTitle());
        assertEquals(30000, book.getPrice());
        assertEquals(0, book.getStockQuantity());
        assertEquals(Book.Status.SOLD_OUT, book.getStatus());
    }

    // 16. 선택 입력값 삭제
    @Test
    void 선택_입력값을_NULL로_수정하면_삭제된다() {

        Book book = new Book(
                "Java 프로그래밍 입문",
                "테스트 저자",
                "테스트 출판사",
                "9780000000019",
                "BACKEND",
                "Java 기초 학습 교재",
                28000,
                10,
                "https://example.com/book.jpg",
                Book.Status.ON_SALE
        );

        book.updateDetails(
                book.getTitle(),
                book.getAuthor(),
                null,
                null,
                book.getCategory(),
                null,
                book.getPrice(),
                null
        );

        assertNull(book.getPublisher());
        assertNull(book.getIsbn());
        assertNull(book.getDescription());
        assertNull(book.getImageUrl());

        assertEquals(
                "Java 프로그래밍 입문", book.getTitle()
        );
        assertEquals("테스트 저자", book.getAuthor());
        assertEquals("BACKEND", book.getCategory());
        assertEquals(28000, book.getPrice());
        assertEquals(10, book.getStockQuantity());
        assertEquals(Book.Status.ON_SALE, book.getStatus());
    }

    // 17. 빈 ISBN 수정
    @Test
    void 빈_ISBN으로_수정하면_NULL로_변환() {

        Book book = createBook(
                28000, 10, "9780000000019", null
        );

        book.updateDetails(
                book.getTitle(),
                book.getAuthor(),
                book.getPublisher(),
                "",
                book.getCategory(),
                book.getDescription(),
                book.getPrice(),
                book.getImageUrl()
        );

        assertNull(book.getIsbn());
    }

    // 18. 공백 ISBN 수정
    @Test
    void 공백_ISBN으로_수정하면_NULL로_변환() {

        Book book = createBook(
                28000, 10, "9780000000019", null
        );

        book.updateDetails(
                book.getTitle(),
                book.getAuthor(),
                book.getPublisher(),
                "   ",
                book.getCategory(),
                book.getDescription(),
                book.getPrice(),
                book.getImageUrl()
        );

        assertNull(book.getIsbn());
    }

    // 19. 가격 0으로 수정
    @Test
    void 가격을_0으로_수정_가능() {

        Book book = createBook(
                28000, 10, null, null
        );

        book.updateDetails(
                book.getTitle(),
                book.getAuthor(),
                book.getPublisher(),
                book.getIsbn(),
                book.getCategory(),
                book.getDescription(),
                0,
                book.getImageUrl()
        );

        assertEquals(0, book.getPrice());
        assertEquals(10, book.getStockQuantity());
        assertEquals(Book.Status.ON_SALE, book.getStatus());
    }

    // 20. 음수 가격 수정 거부 및 기존 정보 유지
    @Test
    void 음수_가격으로_수정하면_실패하고_기존_정보_유지() {

        Book book = createBook(
                28000, 10, "9780000000019", null
        );

        long originalVersion = book.getVersion();

        IllegalArgumentException exception =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> book.updateDetails(
                                "수정 교재",
                                "수정 저자",
                                "수정 출판사",
                                "9781234567897",
                                "FRAMEWORK",
                                "수정 설명",
                                -1,
                                "https://example.com/updated.jpg"
                        )
                );

        assertEquals(
                "가격은 0 이상이어야 합니다.",
                exception.getMessage()
        );

        assertEquals(
                "Java 프로그래밍 입문", book.getTitle()
        );
        assertEquals("테스트 저자", book.getAuthor());
        assertEquals("테스트 출판사", book.getPublisher());
        assertEquals("9780000000019", book.getIsbn());
        assertEquals("BACKEND", book.getCategory());
        assertEquals(
                "Java 기초 학습 교재", book.getDescription()
        );
        assertEquals(28000, book.getPrice());
        assertNull(book.getImageUrl());

        assertEquals(10, book.getStockQuantity());
        assertEquals(Book.Status.ON_SALE, book.getStatus());
        assertEquals(originalVersion, book.getVersion());
    }

    // ------------------------------------------------------------------
    // 관리자 교재 판매 상태 변경
    // ------------------------------------------------------------------

    // 21. 판매 중인 교재 판매 중지
    @Test
    void 판매_중인_교재_판매_중지() {
        Book book = createBook(28000, 10, null, Book.Status.ON_SALE);

        book.changeStatus(Book.Status.INACTIVE);

        assertEquals(Book.Status.INACTIVE, book.getStatus());
        assertEquals(10, book.getStockQuantity());
    }

    // 22. 품절 교재 판매 중지
    @Test
    void 품절_교재_판매_중지() {
        Book book = createBook(28000, 0, null, Book.Status.SOLD_OUT);

        book.changeStatus(Book.Status.INACTIVE);

        assertEquals(Book.Status.INACTIVE, book.getStatus());
        assertEquals(0, book.getStockQuantity());
    }

    // 23. 재고가 있는 교재 판매 재개
    @Test
    void 재고가_있는_교재_판매_재개() {
        Book book = createBook(28000, 10, null, Book.Status.INACTIVE);

        book.changeStatus(Book.Status.ON_SALE);

        assertEquals(Book.Status.ON_SALE, book.getStatus());
        assertEquals(10, book.getStockQuantity());
    }

    // 24. 재고가 없는 교재 판매 재개 실패
    @Test
    void 재고가_없는_교재_판매_재개_실패() {
        Book book = createBook(28000, 0, null, Book.Status.INACTIVE);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> book.changeStatus(Book.Status.ON_SALE));

        assertEquals("재고와 판매 상태가 일치하지 않습니다.",
                exception.getMessage());
        assertEquals(Book.Status.INACTIVE, book.getStatus());
        assertEquals(0, book.getStockQuantity());
    }

    // 25. 동일한 판매 상태 재지정
    @Test
    void 동일한_판매_상태로_변경_가능() {
        Book active = createBook(28000, 10, null, Book.Status.ON_SALE);
        Book inactive = createBook(28000, 0, null, Book.Status.INACTIVE);

        active.changeStatus(Book.Status.ON_SALE);
        inactive.changeStatus(Book.Status.INACTIVE);

        assertEquals(Book.Status.ON_SALE, active.getStatus());
        assertEquals(10, active.getStockQuantity());
        assertEquals(Book.Status.INACTIVE, inactive.getStatus());
        assertEquals(0, inactive.getStockQuantity());
    }

    // 26. 판매 상태 이외의 정보 유지
    @Test
    void 판매_상태_변경_후_기본_정보와_재고_유지() {
        Book book = new Book(
                "Java 프로그래밍 입문", "테스트 저자", "테스트 출판사",
                "9780000000019", "BACKEND", "Java 기초 학습 교재",
                28000, 10, "https://example.com/book.jpg", Book.Status.ON_SALE);
        long originalVersion = book.getVersion();

        book.changeStatus(Book.Status.INACTIVE);

        assertEquals(Book.Status.INACTIVE, book.getStatus());
        assertEquals("Java 프로그래밍 입문", book.getTitle());
        assertEquals("테스트 저자", book.getAuthor());
        assertEquals("테스트 출판사", book.getPublisher());
        assertEquals("9780000000019", book.getIsbn());
        assertEquals("BACKEND", book.getCategory());
        assertEquals("Java 기초 학습 교재", book.getDescription());
        assertEquals(28000, book.getPrice());
        assertEquals(10, book.getStockQuantity());
        assertEquals("https://example.com/book.jpg", book.getImageUrl());
        assertEquals(originalVersion, book.getVersion());
    }
}
