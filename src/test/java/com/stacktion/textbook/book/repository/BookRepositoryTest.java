package com.stacktion.textbook.book.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.global.config.JpaAuditingConfig;

import jakarta.persistence.EntityManager;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:booktest;MODE=MySQL;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
@Import(JpaAuditingConfig.class)
class BookRepositoryTest {

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private EntityManager entityManager;

    // 테스트용 교재 생성
    private Book createBook(
            String title,
            String author,
            String category,
            String description,
            int price,
            int stockQuantity,
            Book.Status status
    ) {
        return new Book(
                title,
                author,
                "테스트 출판사",
                null,
                category,
                description,
                price,
                stockQuantity,
                null,
                status
        );
    }

    // ISBN 검증용 교재 생성
    private Book createBookWithIsbn(String title, String isbn) {
        return new Book(
                title,
                "테스트 저자",
                "테스트 출판사",
                isbn,
                "BACKEND",
                "테스트 설명",
                28000,
                10,
                null,
                Book.Status.ON_SALE
        );
    }

    // Entity 생성자 검증을 우회하여 DB 제약조건 확인
    private void insertBookDirectly(
            int price,
            int stockQuantity,
            String status
    ) {
        entityManager.createNativeQuery("""
                INSERT INTO books (
                    title, author, category, price,
                    stock_quantity, status, version,
                    created_at, updated_at
                )
                VALUES (
                    '테스트 교재', '테스트 저자', 'BACKEND',
                    :price, :stockQuantity, :status, 0,
                    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
                )
                """)
                .setParameter("price", price)
                .setParameter("stockQuantity", stockQuantity)
                .setParameter("status", status)
                .executeUpdate();
    }

    // H2의 CHECK 제약조건 위반 여부 확인
    private void assertCheckViolation(
            int price,
            int stockQuantity,
            String status
    ) {
        assertThatThrownBy(() ->
                insertBookDirectly(price, stockQuantity, status)
        ).isInstanceOfSatisfying(
                ConstraintViolationException.class,
                exception -> assertThat(exception.getSQLState())
                        .isEqualTo("23513")
        );
    }

    // 01. 교재 저장 및 ID 생성
    @Test
    @DisplayName("교재 저장 및 ID 생성")
    void saveBook() {

        Book book = createBook(
                "Java 프로그래밍 입문",
                "테스트 저자",
                "BACKEND",
                "Java 기본 문법 학습",
                28000,
                50,
                Book.Status.ON_SALE
        );

        Book savedBook = bookRepository.saveAndFlush(book);

        assertThat(savedBook.getId()).isNotNull();
        assertThat(savedBook.getTitle())
                .isEqualTo("Java 프로그래밍 입문");
        assertThat(savedBook.getPrice()).isEqualTo(28000);
        assertThat(savedBook.getStockQuantity()).isEqualTo(50);
    }

    // 02. 생성 및 수정 시간 자동 기록
    @Test
    @DisplayName("교재 생성 및 수정 시간 자동 기록")
    void auditingFields() {

        Book book = createBook(
                "Spring Boot 입문",
                "테스트 저자",
                "BACKEND",
                "Spring Boot 기본 학습",
                30000,
                20,
                Book.Status.ON_SALE
        );

        Book savedBook = bookRepository.saveAndFlush(book);

        assertThat(savedBook.getCreatedAt()).isNotNull();
        assertThat(savedBook.getUpdatedAt()).isNotNull();
    }

    // 03. 공개 교재 목록 조회
    @Test
    @DisplayName("공개 교재 목록 조회")
    void searchPublicBooks() {

        bookRepository.saveAndFlush(createBook(
                "Java 입문", "테스트 저자", "BACKEND",
                "Java 학습", 28000, 50, Book.Status.ON_SALE
        ));

        Page<Book> result = bookRepository.searchPublicBooks(
                null, null, Book.Status.INACTIVE,
                PageRequest.of(0, 20)
        );

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent())
                .extracting(Book::getTitle)
                .containsExactly("Java 입문");
    }

    // 04. 판매 중지 교재 제외
    @Test
    @DisplayName("판매 중지 교재는 공개 목록에서 제외")
    void excludesInactive() {

        bookRepository.saveAndFlush(createBook(
                "Java 입문", "테스트 저자", "BACKEND",
                "설명", 28000, 50, Book.Status.ON_SALE
        ));

        bookRepository.saveAndFlush(createBook(
                "Docker 입문", "테스트 저자", "DEVOPS",
                "설명", 32000, 12, Book.Status.INACTIVE
        ));

        Page<Book> result = bookRepository.searchPublicBooks(
                null, null, Book.Status.INACTIVE,
                PageRequest.of(0, 20)
        );

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent())
                .extracting(Book::getTitle)
                .containsExactly("Java 입문");
    }

    // 05. 품절 교재 포함
    @Test
    @DisplayName("품절 교재는 공개 목록에 포함")
    void includesSoldOut() {

        bookRepository.saveAndFlush(createBook(
                "SQL 입문", "테스트 저자", "DATABASE",
                "설명", 36000, 0, Book.Status.SOLD_OUT
        ));

        Page<Book> result = bookRepository.searchPublicBooks(
                null, null, Book.Status.INACTIVE,
                PageRequest.of(0, 20)
        );

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent())
                .extracting(Book::getStatus)
                .containsExactly(Book.Status.SOLD_OUT);
    }

    // 06. 제목 검색
    @Test
    @DisplayName("교재 제목으로 키워드 검색")
    void searchesByTitle() {

        bookRepository.saveAndFlush(createBook(
                "Java 프로그래밍", "저자 A", "BACKEND",
                "기초 학습", 28000, 10, Book.Status.ON_SALE
        ));

        bookRepository.saveAndFlush(createBook(
                "Python 프로그래밍", "저자 B", "AI",
                "기초 학습", 26000, 10, Book.Status.ON_SALE
        ));

        Page<Book> result = bookRepository.searchPublicBooks(
                "Java", null, Book.Status.INACTIVE,
                PageRequest.of(0, 20)
        );

        assertThat(result.getContent())
                .extracting(Book::getTitle)
                .containsExactly("Java 프로그래밍");
    }

    // 07. 저자 검색
    @Test
    @DisplayName("교재 저자로 키워드 검색")
    void searchesByAuthor() {

        bookRepository.saveAndFlush(createBook(
                "프로그래밍 입문", "김개발", "BACKEND",
                "기초 학습", 28000, 10, Book.Status.ON_SALE
        ));

        bookRepository.saveAndFlush(createBook(
                "데이터베이스 입문", "이데이터", "DATABASE",
                "기초 학습", 27000, 10, Book.Status.ON_SALE
        ));

        Page<Book> result = bookRepository.searchPublicBooks(
                "김개발", null, Book.Status.INACTIVE,
                PageRequest.of(0, 20)
        );

        assertThat(result.getContent())
                .extracting(Book::getTitle)
                .containsExactly("프로그래밍 입문");
    }

    // 08. 설명 검색 및 null 설명 처리
    @Test
    @DisplayName("교재 설명 검색 및 null 설명 처리")
    void searchesByDescription() {

        bookRepository.saveAndFlush(createBook(
                "백엔드 개발", "저자 A", "BACKEND",
                "Spring Boot 실전 학습",
                38000, 10, Book.Status.ON_SALE
        ));

        bookRepository.saveAndFlush(createBook(
                "프론트엔드 개발", "저자 B", "FRONTEND",
                null, 35000, 10, Book.Status.ON_SALE
        ));

        Page<Book> result = bookRepository.searchPublicBooks(
                "Spring Boot", null, Book.Status.INACTIVE,
                PageRequest.of(0, 20)
        );

        assertThat(result.getContent())
                .extracting(Book::getTitle)
                .containsExactly("백엔드 개발");
    }

    // 09. 대소문자 구분 없는 검색
    @Test
    @DisplayName("영문 키워드는 대소문자를 구분하지 않음")
    void searchesIgnoringCase() {

        bookRepository.saveAndFlush(createBook(
                "Java 입문", "저자 A", "BACKEND",
                "기초", 28000, 10, Book.Status.ON_SALE
        ));

        bookRepository.saveAndFlush(createBook(
                "Spring 입문", "저자 B", "BACKEND",
                "java 기반 개발", 30000, 10, Book.Status.ON_SALE
        ));

        bookRepository.saveAndFlush(createBook(
                "React 입문", "저자 C", "FRONTEND",
                null, 35000, 10, Book.Status.ON_SALE
        ));

        Page<Book> result = bookRepository.searchPublicBooks(
                "JAVA", null, Book.Status.INACTIVE,
                PageRequest.of(0, 20)
        );

        assertThat(result.getContent())
                .extracting(Book::getTitle)
                .containsExactlyInAnyOrder(
                        "Java 입문", "Spring 입문"
                );
    }

    // 10. 카테고리 필터링
    @Test
    @DisplayName("카테고리별 교재 목록 조회")
    void filtersByCategory() {

        bookRepository.saveAndFlush(createBook(
                "Java 입문", "저자 A", "BACKEND",
                "설명", 28000, 10, Book.Status.ON_SALE
        ));

        bookRepository.saveAndFlush(createBook(
                "Python 입문", "저자 B", "AI",
                "설명", 26000, 10, Book.Status.ON_SALE
        ));

        Page<Book> result = bookRepository.searchPublicBooks(
                null, "BACKEND", Book.Status.INACTIVE,
                PageRequest.of(0, 20)
        );

        assertThat(result.getContent())
                .extracting(Book::getTitle)
                .containsExactly("Java 입문");
    }

    // 11. 키워드와 카테고리 복합 검색
    @Test
    @DisplayName("키워드와 카테고리는 AND 조건으로 검색")
    void searchesByKeywordAndCategory() {

        bookRepository.saveAndFlush(createBook(
                "Java 입문", "저자 A", "BACKEND",
                "설명", 28000, 10, Book.Status.ON_SALE
        ));

        bookRepository.saveAndFlush(createBook(
                "JavaScript 입문", "저자 B", "FRONTEND",
                "설명", 30000, 10, Book.Status.ON_SALE
        ));

        bookRepository.saveAndFlush(createBook(
                "Spring 입문", "저자 C", "BACKEND",
                "설명", 38000, 10, Book.Status.ON_SALE
        ));

        Page<Book> result = bookRepository.searchPublicBooks(
                "Java", "BACKEND", Book.Status.INACTIVE,
                PageRequest.of(0, 20)
        );

        assertThat(result.getContent())
                .extracting(Book::getTitle)
                .containsExactly("Java 입문");
    }

    // 12. 가격 정렬
    @Test
    @DisplayName("교재 가격 오름차순 및 내림차순 정렬")
    void sortsByPrice() {

        bookRepository.saveAndFlush(createBook(
                "교재 A", "저자", "BACKEND",
                "설명", 30000, 10, Book.Status.ON_SALE
        ));

        bookRepository.saveAndFlush(createBook(
                "교재 B", "저자", "BACKEND",
                "설명", 20000, 10, Book.Status.ON_SALE
        ));

        bookRepository.saveAndFlush(createBook(
                "교재 C", "저자", "BACKEND",
                "설명", 40000, 10, Book.Status.ON_SALE
        ));

        Page<Book> ascending = bookRepository.searchPublicBooks(
                null, null, Book.Status.INACTIVE,
                PageRequest.of(0, 20,
                        Sort.by(Sort.Direction.ASC, "price"))
        );

        Page<Book> descending = bookRepository.searchPublicBooks(
                null, null, Book.Status.INACTIVE,
                PageRequest.of(0, 20,
                        Sort.by(Sort.Direction.DESC, "price"))
        );

        assertThat(ascending.getContent())
                .extracting(Book::getPrice)
                .containsExactly(20000, 30000, 40000);

        assertThat(descending.getContent())
                .extracting(Book::getPrice)
                .containsExactly(40000, 30000, 20000);
    }

    // 13. 동일 가격 교재 2차 정렬
    @Test
    @DisplayName("동일 가격 교재는 ID 오름차순으로 정렬")
    void sortsByPriceThenId() {

        Book first = bookRepository.saveAndFlush(createBook(
                "교재 A", "저자", "AI",
                "설명", 36000, 5, Book.Status.ON_SALE
        ));

        Book second = bookRepository.saveAndFlush(createBook(
                "교재 B", "저자", "DATABASE",
                "설명", 36000, 5, Book.Status.ON_SALE
        ));

        Book cheap = bookRepository.saveAndFlush(createBook(
                "교재 C", "저자", "AI",
                "설명", 20000, 5, Book.Status.ON_SALE
        ));

        Page<Book> ascending = bookRepository.searchPublicBooks(
                null, null, Book.Status.INACTIVE,
                PageRequest.of(0, 20,
                        Sort.by(Sort.Direction.ASC, "price")
                                .and(Sort.by(Sort.Direction.ASC, "id")))
        );

        Page<Book> descending = bookRepository.searchPublicBooks(
                null, null, Book.Status.INACTIVE,
                PageRequest.of(0, 20,
                        Sort.by(Sort.Direction.DESC, "price")
                                .and(Sort.by(Sort.Direction.ASC, "id")))
        );

        assertThat(ascending.getContent())
                .extracting(Book::getId)
                .containsExactly(
                        cheap.getId(), first.getId(), second.getId()
                );

        assertThat(descending.getContent())
                .extracting(Book::getId)
                .containsExactly(
                        first.getId(), second.getId(), cheap.getId()
                );
    }

    // 14. 페이징
    @Test
    @DisplayName("교재 목록 페이징 및 전체 페이지 수 확인")
    void paginatesBooks() {

        for (int i = 1; i <= 5; i++) {
            bookRepository.saveAndFlush(createBook(
                    "교재 " + i, "저자", "BACKEND",
                    "설명", 20000, 10, Book.Status.ON_SALE
            ));
        }

        Sort sort = Sort.by(Sort.Direction.ASC, "id");

        Page<Book> firstPage = bookRepository.searchPublicBooks(
                null, null, Book.Status.INACTIVE,
                PageRequest.of(0, 2, sort)
        );

        Page<Book> lastPage = bookRepository.searchPublicBooks(
                null, null, Book.Status.INACTIVE,
                PageRequest.of(2, 2, sort)
        );

        assertThat(firstPage.getTotalElements()).isEqualTo(5);
        assertThat(firstPage.getTotalPages()).isEqualTo(3);
        assertThat(firstPage.getNumber()).isZero();
        assertThat(firstPage.isFirst()).isTrue();
        assertThat(firstPage.isLast()).isFalse();

        assertThat(firstPage.getContent())
                .extracting(Book::getTitle)
                .containsExactly("교재 1", "교재 2");

        assertThat(lastPage.isFirst()).isFalse();
        assertThat(lastPage.isLast()).isTrue();

        assertThat(lastPage.getContent())
                .extracting(Book::getTitle)
                .containsExactly("교재 5");
    }

    // 15. 검색 결과 없음
    @Test
    @DisplayName("일치하는 교재가 없으면 빈 목록 반환")
    void returnsEmptySearchResult() {

        bookRepository.saveAndFlush(createBook(
                "Java 입문", "저자", "BACKEND",
                "설명", 28000, 10, Book.Status.ON_SALE
        ));

        Page<Book> result = bookRepository.searchPublicBooks(
                "존재하지않는교재", null, Book.Status.INACTIVE,
                PageRequest.of(0, 20)
        );

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
        assertThat(result.getTotalPages()).isZero();
    }

    // 16. 정상 및 품절 교재 상세 조회
    @Test
    @DisplayName("판매 중 및 품절 교재 상세 조회 가능")
    void findsPublicBookById() {

        Book onSale = bookRepository.saveAndFlush(createBook(
                "Java 입문", "저자", "BACKEND",
                "설명", 28000, 10, Book.Status.ON_SALE
        ));

        Book soldOut = bookRepository.saveAndFlush(createBook(
                "SQL 입문", "저자", "DATABASE",
                "설명", 36000, 0, Book.Status.SOLD_OUT
        ));

        assertThat(bookRepository.findByIdAndStatusNot(
                onSale.getId(), Book.Status.INACTIVE
        )).isPresent();

        assertThat(bookRepository.findByIdAndStatusNot(
                soldOut.getId(), Book.Status.INACTIVE
        )).isPresent();
    }

    // 17. 판매 중지 교재 상세 조회 제외
    @Test
    @DisplayName("판매 중지 교재는 상세 조회에서 제외")
    void excludesInactiveBookDetail() {

        Book inactive = bookRepository.saveAndFlush(createBook(
                "Docker 입문", "저자", "DEVOPS",
                "설명", 32000, 12, Book.Status.INACTIVE
        ));

        assertThat(bookRepository.findByIdAndStatusNot(
                inactive.getId(), Book.Status.INACTIVE
        )).isEmpty();
    }

    // 18. 존재하지 않는 교재 조회
    @Test
    @DisplayName("존재하지 않는 교재 ID는 빈 결과 반환")
    void returnsEmptyForMissingBook() {

        assertThat(bookRepository.findByIdAndStatusNot(
                Long.MAX_VALUE, Book.Status.INACTIVE
        )).isEmpty();
    }

    // 19. 특수문자 검색
    @Test
    @DisplayName("특수문자를 와일드카드가 아닌 일반 문자로 검색")
    void searchesEscapedSpecialCharacters() {

        bookRepository.saveAndFlush(createBook(
                "Java 100% 활용", "저자", "BACKEND",
                "설명", 28000, 10, Book.Status.ON_SALE
        ));

        bookRepository.saveAndFlush(createBook(
                "Java_Basic", "저자", "BACKEND",
                "설명", 30000, 10, Book.Status.ON_SALE
        ));

        bookRepository.saveAndFlush(createBook(
                "Java 시작!", "저자", "BACKEND",
                "설명", 32000, 10, Book.Status.ON_SALE
        ));

        bookRepository.saveAndFlush(createBook(
                "Java 일반 교재", "저자", "BACKEND",
                "설명", 25000, 10, Book.Status.ON_SALE
        ));

        PageRequest pageable = PageRequest.of(0, 20);

        Page<Book> percentResult = bookRepository.searchPublicBooks(
                "!%", null, Book.Status.INACTIVE, pageable
        );

        Page<Book> underscoreResult = bookRepository.searchPublicBooks(
                "!_", null, Book.Status.INACTIVE, pageable
        );

        Page<Book> exclamationResult = bookRepository.searchPublicBooks(
                "!!", null, Book.Status.INACTIVE, pageable
        );

        assertThat(percentResult.getContent())
                .extracting(Book::getTitle)
                .containsExactly("Java 100% 활용");

        assertThat(underscoreResult.getContent())
                .extracting(Book::getTitle)
                .containsExactly("Java_Basic");

        assertThat(exclamationResult.getContent())
                .extracting(Book::getTitle)
                .containsExactly("Java 시작!");
    }

    // 20. ISBN 중복 저장 거부
    @Test
    @DisplayName("동일한 ISBN을 가진 교재는 중복 저장 불가")
    void rejectsDuplicateIsbn() {

        bookRepository.saveAndFlush(createBookWithIsbn(
                "교재 A", "9780000000019"
        ));

        assertThatThrownBy(() ->
                bookRepository.saveAndFlush(createBookWithIsbn(
                        "교재 B", "9780000000019"
                ))
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    // 21. ISBN null 중복 허용
    @Test
    @DisplayName("ISBN이 null인 교재는 여러 건 저장 가능")
    void allowsMultipleNullIsbn() {

        Book first = bookRepository.saveAndFlush(
                createBookWithIsbn("교재 A", null)
        );

        Book second = bookRepository.saveAndFlush(
                createBookWithIsbn("교재 B", null)
        );

        assertThat(first.getId()).isNotNull();
        assertThat(second.getId()).isNotNull();
        assertThat(first.getId()).isNotEqualTo(second.getId());

        assertThat(first.getIsbn()).isNull();
        assertThat(second.getIsbn()).isNull();

        assertThat(bookRepository.count()).isEqualTo(2);
    }

    // 22. 음수 가격 DB CHECK
    @Test
    @DisplayName("DB CHECK는 음수 가격 저장을 거부")
    void rejectsNegativePriceAtDatabase() {

        assertCheckViolation(-1000, 10, "ON_SALE");
    }

    // 23. 음수 재고 DB CHECK
    @Test
    @DisplayName("DB CHECK는 음수 재고 저장을 거부")
    void rejectsNegativeStockAtDatabase() {

        assertCheckViolation(28000, -1, "INACTIVE");
    }

    // 24. 재고 0인 ON_SALE DB CHECK
    @Test
    @DisplayName("DB CHECK는 재고 0인 ON_SALE 저장을 거부")
    void rejectsOnSaleWithoutStockAtDatabase() {

        assertCheckViolation(28000, 0, "ON_SALE");
    }

    // 25. 재고가 양수인 SOLD_OUT DB CHECK
    @Test
    @DisplayName("DB CHECK는 재고가 양수인 SOLD_OUT 저장을 거부")
    void rejectsSoldOutWithStockAtDatabase() {

        assertCheckViolation(28000, 10, "SOLD_OUT");
    }

    // 26. 정상 가격 및 재고·판매 상태 조합 허용
    @Test
    @DisplayName("DB CHECK는 유효한 가격과 재고 및 판매 상태 조합을 허용")
    void allowsValidCombinationsAtDatabase() {

        insertBookDirectly(28000, 10, "ON_SALE");
        insertBookDirectly(28000, 0, "SOLD_OUT");
        insertBookDirectly(28000, 12, "INACTIVE");
        insertBookDirectly(28000, 0, "INACTIVE");
        insertBookDirectly(0, 10, "ON_SALE");

        assertThat(bookRepository.count()).isEqualTo(5);
    }

    // 27. 빈 ISBN 정규화 및 중복 저장 허용
    @Test
    @DisplayName("빈 문자열과 공백 ISBN은 null로 저장")
    void normalizesBlankIsbnAtDatabase() {

        Book first = bookRepository.saveAndFlush(
                createBookWithIsbn("교재 A", "")
        );

        Book second = bookRepository.saveAndFlush(
                createBookWithIsbn("교재 B", "   ")
        );

        Long firstId = first.getId();
        Long secondId = second.getId();

        entityManager.clear();

        Book savedFirst = bookRepository.findById(firstId)
                .orElseThrow();

        Book savedSecond = bookRepository.findById(secondId)
                .orElseThrow();

        assertThat(savedFirst.getIsbn()).isNull();
        assertThat(savedSecond.getIsbn()).isNull();

        assertThat(bookRepository.count()).isEqualTo(2);
    }

    // 28. 등록된 ISBN 존재 확인
    @Test
    @DisplayName("등록된 ISBN은 존재 여부 조회에서 true 반환")
    void existsByRegisteredIsbn() {

        bookRepository.saveAndFlush(createBookWithIsbn(
                "교재 A", "9780000000019"
        ));

        assertThat(bookRepository.existsByIsbn("9780000000019"))
                .isTrue();
    }

    // 29. 등록되지 않은 ISBN 존재 확인
    @Test
    @DisplayName("등록되지 않은 ISBN은 존재 여부 조회에서 false 반환")
    void doesNotExistByUnregisteredIsbn() {

        bookRepository.saveAndFlush(createBookWithIsbn(
                "교재 A", "9780000000019"
        ));

        assertThat(bookRepository.existsByIsbn("9790000000001"))
                .isFalse();
    }

    // 30. null ISBN 존재 확인
    @Test
    @DisplayName("ISBN이 null인 교재가 있으면 null 조회는 true 반환")
    void existsByNullIsbn() {

        bookRepository.saveAndFlush(createBookWithIsbn("교재 A", null));

        assertThat(bookRepository.existsByIsbn(null)).isTrue();
    }
    // 31. 자기 자신의 ISBN 제외
    @Test
    @DisplayName("자기 자신의 ISBN은 중복 검사에서 제외")
    void excludesOwnIsbn() {
        Book book = bookRepository.saveAndFlush(
                createBookWithIsbn("교재 A", "9780000000019")
        );

        assertThat(bookRepository.existsByIsbnAndIdNot(
                book.getIsbn(), book.getId()
        )).isFalse();
    }

    // 32. 다른 교재의 ISBN 중복
    @Test
    @DisplayName("다른 교재의 ISBN은 중복으로 판단")
    void detectsOtherBookIsbn() {
        Book target = bookRepository.saveAndFlush(
                createBookWithIsbn("교재 A", "9780000000019")
        );
        Book other = bookRepository.saveAndFlush(
                createBookWithIsbn("교재 B", "9790000000001")
        );

        assertThat(bookRepository.existsByIsbnAndIdNot(
                other.getIsbn(), target.getId()
        )).isTrue();
    }

    // 33. 미등록 ISBN
    @Test
    @DisplayName("등록되지 않은 ISBN은 중복이 아님")
    void allowsUnregisteredIsbn() {
        Book book = bookRepository.saveAndFlush(
                createBookWithIsbn("교재 A", "9780000000019")
        );

        assertThat(bookRepository.existsByIsbnAndIdNot(
                "9790000000001", book.getId()
        )).isFalse();
    }

    // 34. 판매 중지 교재 ISBN 중복
    @Test
    @DisplayName("판매 중지 교재의 ISBN도 중복으로 판단")
    void detectsInactiveBookIsbn() {
        Book target = bookRepository.saveAndFlush(
                createBookWithIsbn("교재 A", "9780000000019")
        );
        Book inactive = createBookWithIsbn("교재 B", "9790000000001");
        inactive.deactivate();
        bookRepository.saveAndFlush(inactive);

        assertThat(bookRepository.existsByIsbnAndIdNot(
                inactive.getIsbn(), target.getId()
        )).isTrue();
    }

    // 35. 기본 정보 수정 및 버전 증가
    @Test
    @DisplayName("교재 기본 정보 수정 후 DB에 반영되고 version이 증가")
    void incrementsVersionOnUpdate() {
        Book book = bookRepository.saveAndFlush(
                createBookWithIsbn("교재 A", "9780000000019")
        );
        Long id = book.getId();
        long before = book.getVersion();

        book.updateDetails(
                "수정 교재", "수정 저자", null, "9790000000001",
                "FRAMEWORK", null, 30000, null
        );
        bookRepository.flush();
        entityManager.clear();

        Book saved = bookRepository.findById(id).orElseThrow();
        assertThat(saved.getTitle()).isEqualTo("수정 교재");
        assertThat(saved.getAuthor()).isEqualTo("수정 저자");
        assertThat(saved.getPublisher()).isNull();
        assertThat(saved.getIsbn()).isEqualTo("9790000000001");
        assertThat(saved.getCategory()).isEqualTo("FRAMEWORK");
        assertThat(saved.getDescription()).isNull();
        assertThat(saved.getPrice()).isEqualTo(30000);
        assertThat(saved.getImageUrl()).isNull();
        assertThat(saved.getStockQuantity()).isEqualTo(10);
        assertThat(saved.getStatus()).isEqualTo(Book.Status.ON_SALE);
        assertThat(saved.getVersion()).isEqualTo(before + 1);
    }

    // 36. 오래된 버전의 교재 수정 거부
    @Test
    @DisplayName("오래된 version으로 교재 수정 시 낙관적 락 예외 발생")
    void rejectsStaleVersion() {
        Book book = bookRepository.saveAndFlush(
                createBookWithIsbn("교재 A", null)
        );
        entityManager.detach(book);

        int updated = entityManager.createNativeQuery("""
                UPDATE books
                SET stock_quantity = 5, version = version + 1
                WHERE book_id = :id
                """)
                .setParameter("id", book.getId())
                .executeUpdate();
        assertThat(updated).isEqualTo(1);

        book.updateDetails(
                "수정 교재", book.getAuthor(), book.getPublisher(),
                book.getIsbn(), book.getCategory(), book.getDescription(),
                30000, book.getImageUrl()
        );

        assertThatThrownBy(() -> bookRepository.saveAndFlush(book))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }
}
