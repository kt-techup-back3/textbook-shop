package com.stacktion.textbook.order.repository;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.global.config.JpaAuditingConfig;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.order.dto.OrderDetailResponse;
import com.stacktion.textbook.order.dto.OrderSummaryResponse;
import com.stacktion.textbook.order.entity.Order;
import com.stacktion.textbook.order.entity.OrderItem;

import jakarta.persistence.EntityManager;

import java.time.LocalDateTime;

import org.hibernate.Hibernate;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:orderquerytest;MODE=MySQL;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.generate_statistics=true"
})
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
@Import(JpaAuditingConfig.class)
class OrderQueryRepositoryTest {

    private static final Sort ORDER_SORT = Sort.by(
            Sort.Order.desc("createdAt"),
            Sort.Order.desc("id")
    );

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private EntityManager entityManager;

    private Member member;
    private Member otherMember;

    private Book book;
    private Book secondBook;

    private Statistics statistics;

    @BeforeEach
    void setUp() {
        statistics = entityManager
                .getEntityManagerFactory()
                .unwrap(SessionFactory.class)
                .getStatistics();

        member = createMember("order@test.com");
        otherMember = createMember("other@test.com");

        book = createBook(
                "Spring Boot 실전 입문", 32000
        );

        secondBook = createBook(
                "Java 프로그래밍 입문", 28000
        );

        entityManager.flush();
    }

    private Member createMember(String email) {
        Member savedMember = Member.builder()
                .email(email)
                .password("test-password")
                .name("테스트 회원")
                .role("USER")
                .build();

        entityManager.persist(savedMember);

        return savedMember;
    }

    private Book createBook(String title, int price) {
        Book savedBook = new Book(
                title,
                "테스트 저자",
                "테스트 출판사",
                null,
                "BACKEND",
                "테스트 교재",
                price,
                10,
                null,
                Book.Status.ON_SALE
        );

        entityManager.persist(savedBook);

        return savedBook;
    }

    private Order createOrder(
            Member owner,
            int quantity
    ) {
        Order order = Order.create(owner);

        order.addItem(book, quantity);

        return orderRepository.saveAndFlush(order);
    }

    // 정렬 검증용 생성일 설정
    private void updateCreatedAt(
            Long orderId,
            LocalDateTime createdAt
    ) {
        entityManager.createNativeQuery("""
                UPDATE orders
                SET created_at = :createdAt
                WHERE order_id = :orderId
                """)
                .setParameter("createdAt", createdAt)
                .setParameter("orderId", orderId)
                .executeUpdate();
    }

    private void clearPersistenceContext() {
        entityManager.flush();
        entityManager.clear();
    }

    private PageRequest pageRequest(int page, int size) {
        return PageRequest.of(page, size, ORDER_SORT);
    }

    // 01. 회원별 주문 목록 분리 및 전체 상태 조회
    @Test
    @DisplayName("본인 주문만 조회하고 모든 주문 상태를 포함한다")
    void findsOnlyMemberOrders() {
        Order pending = createOrder(member, 1);

        Order paid = createOrder(member, 2);
        paid.markPaid();

        Order cancelled = createOrder(member, 3);
        cancelled.markCancelled();

        Order otherOrder = createOrder(otherMember, 1);

        clearPersistenceContext();

        Page<Order> result =
                orderRepository.findAllByMember_Id(
                        member.getId(),
                        pageRequest(0, 10)
                );

        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getContent()).hasSize(3);

        assertThat(result.getContent())
                .extracting(Order::getId)
                .containsExactlyInAnyOrder(
                        pending.getId(),
                        paid.getId(),
                        cancelled.getId()
                )
                .doesNotContain(otherOrder.getId());

        assertThat(result.getContent())
                .extracting(order -> order.getStatus().name())
                .containsExactlyInAnyOrder(
                        "PENDING_PAYMENT",
                        "PAID",
                        "CANCELLED"
                );
    }

    // 02. 최신 주문순 및 동일 생성일 ID 내림차순
    @Test
    @DisplayName("생성일 내림차순과 동일 생성일의 ID 내림차순을 적용한다")
    void sortsByCreatedAtAndIdDescending() {
        Order newest = createOrder(member, 1);
        Order olderFirst = createOrder(member, 2);
        Order olderSecond = createOrder(member, 3);

        LocalDateTime baseTime =
                LocalDateTime.of(2026, 12, 10, 10, 30);

        updateCreatedAt(
                newest.getId(),
                baseTime.plusDays(1)
        );

        updateCreatedAt(
                olderFirst.getId(),
                baseTime
        );

        updateCreatedAt(
                olderSecond.getId(),
                baseTime
        );

        clearPersistenceContext();

        Page<Order> result =
                orderRepository.findAllByMember_Id(
                        member.getId(),
                        pageRequest(0, 10)
                );

        assertThat(result.getContent())
                .extracting(Order::getId)
                .containsExactly(
                        newest.getId(),
                        olderSecond.getId(),
                        olderFirst.getId()
                );
    }

    // 03. 실제 DB 페이징 및 메타데이터
    @Test
    @DisplayName("페이지 번호와 크기에 맞는 주문 및 전체 건수를 반환한다")
    void returnsCorrectPageMetadata() {
        Order first = createOrder(member, 1);
        Order second = createOrder(member, 2);
        Order third = createOrder(member, 3);

        createOrder(otherMember, 1);

        LocalDateTime baseTime =
                LocalDateTime.of(2026, 12, 10, 10, 30);

        updateCreatedAt(first.getId(), baseTime);
        updateCreatedAt(second.getId(), baseTime);
        updateCreatedAt(third.getId(), baseTime);

        clearPersistenceContext();

        Page<Order> firstPage =
                orderRepository.findAllByMember_Id(
                        member.getId(),
                        pageRequest(0, 2)
                );

        Page<Order> secondPage =
                orderRepository.findAllByMember_Id(
                        member.getId(),
                        pageRequest(1, 2)
                );

        assertThat(firstPage.getNumber()).isZero();
        assertThat(firstPage.getSize()).isEqualTo(2);
        assertThat(firstPage.getTotalElements()).isEqualTo(3);
        assertThat(firstPage.getTotalPages()).isEqualTo(2);

        assertThat(firstPage.getContent())
                .extracting(Order::getId)
                .containsExactly(
                        third.getId(),
                        second.getId()
                );

        assertThat(secondPage.getNumber()).isEqualTo(1);
        assertThat(secondPage.getSize()).isEqualTo(2);
        assertThat(secondPage.getTotalElements()).isEqualTo(3);
        assertThat(secondPage.getTotalPages()).isEqualTo(2);

        assertThat(secondPage.getContent())
                .extracting(Order::getId)
                .containsExactly(first.getId());
    }

    // 04. 빈 주문 목록
    @Test
    @DisplayName("본인 주문이 없으면 빈 페이지를 반환한다")
    void returnsEmptyPage() {
        createOrder(otherMember, 1);

        clearPersistenceContext();

        Page<Order> result =
                orderRepository.findAllByMember_Id(
                        member.getId(),
                        pageRequest(0, 10)
                );

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getNumber()).isZero();
        assertThat(result.getSize()).isEqualTo(10);
        assertThat(result.getTotalElements()).isZero();
        assertThat(result.getTotalPages()).isZero();
    }

    // 05. 조회 범위를 벗어난 페이지
    @Test
    @DisplayName("범위 밖 페이지는 빈 목록과 기존 전체 건수를 반환한다")
    void returnsOutOfRangePage() {
        createOrder(member, 1);
        createOrder(member, 2);

        clearPersistenceContext();

        Page<Order> result =
                orderRepository.findAllByMember_Id(
                        member.getId(),
                        pageRequest(5, 10)
                );

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getNumber()).isEqualTo(5);
        assertThat(result.getSize()).isEqualTo(10);
        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getTotalPages()).isEqualTo(1);
    }

    // 06. 상세 조회 Fetch Join 및 분리 상태 DTO 변환
    @Test
    @DisplayName("주문 상품과 교재를 함께 조회하고 분리 후에도 DTO로 변환한다")
    void fetchesOrderItemsAndBooks() {
        Order order = Order.create(member);

        order.addItem(book, 2);
        order.addItem(secondBook, 3);

        orderRepository.saveAndFlush(order);

        Long orderId = order.getId();
        Long memberId = member.getId();

        clearPersistenceContext();
        statistics.clear();

        Order found = orderRepository.findDetailById(orderId)
                .orElseThrow();

        assertThat(statistics.getPrepareStatementCount())
                .isEqualTo(1L);

        assertThat(Hibernate.isInitialized(found.getOrderItems()))
                .isTrue();

        assertThat(found.getOrderItems()).hasSize(2);

        for (OrderItem item : found.getOrderItems()) {
            assertThat(Hibernate.isInitialized(item.getBook()))
                    .isTrue();
        }

        // 소유권 확인 시 추가 SQL 발생 여부
        assertThat(found.getMember().getId())
                .isEqualTo(memberId);

        assertThat(statistics.getPrepareStatementCount())
                .isEqualTo(1L);

        // 영속성 컨텍스트에서 엔티티 분리
        entityManager.clear();

        assertThat(entityManager.contains(found))
                .isFalse();

        OrderDetailResponse response =
                OrderDetailResponse.from(found);

        assertThat(response.orderId()).isEqualTo(orderId);
        assertThat(response.totalPrice()).isEqualTo(148000);
        assertThat(response.items()).hasSize(2);

        assertThat(response.items())
                .extracting(OrderDetailResponse.Item::bookId)
                .containsExactlyInAnyOrder(
                        book.getId(),
                        secondBook.getId()
                );

        assertThat(statistics.getPrepareStatementCount())
                .isEqualTo(1L);
    }

    // 07. 빈 주문 상품 LEFT JOIN FETCH
    @Test
    @DisplayName("주문 상품이 없는 주문도 상세 조회할 수 있다")
    void findsOrderWithoutItems() {
        Order order = Order.create(member);

        orderRepository.saveAndFlush(order);

        Long orderId = order.getId();

        clearPersistenceContext();

        Order found = orderRepository.findDetailById(orderId)
                .orElseThrow();

        assertThat(Hibernate.isInitialized(found.getOrderItems()))
                .isTrue();

        entityManager.clear();

        OrderDetailResponse response =
                OrderDetailResponse.from(found);

        assertThat(response.orderId()).isEqualTo(orderId);
        assertThat(response.items()).isEmpty();
        assertThat(response.totalPrice()).isZero();
    }

    // 08. 존재하지 않는 주문 상세 조회
    @Test
    @DisplayName("존재하지 않는 주문은 빈 Optional을 반환한다")
    void returnsEmptyOptionalForMissingOrder() {
        assertThat(
                orderRepository.findDetailById(Long.MAX_VALUE)
        ).isEmpty();
    }

    // 09. JPA Auditing 생성일 자동 저장
    @Test
    @DisplayName("주문과 주문 상품의 생성일 및 수정일이 자동 저장된다")
    void persistsAuditingTimestamps() {
        Order order = createOrder(member, 2);

        Long orderId = order.getId();

        clearPersistenceContext();

        Order found = orderRepository.findDetailById(orderId)
                .orElseThrow();

        assertThat(found.getCreatedAt()).isNotNull();
        assertThat(found.getUpdatedAt()).isNotNull();

        assertThat(found.getOrderItems()).hasSize(1);

        OrderItem item = found.getOrderItems().get(0);

        assertThat(item.getCreatedAt()).isNotNull();
        assertThat(item.getUpdatedAt()).isNotNull();

        OrderSummaryResponse response =
                OrderSummaryResponse.from(found);

        assertThat(response.createdAt())
                .isEqualTo(found.getCreatedAt());
    }

    // 10. 목록 조회 시 주문 상품 추가 조회 방지
    @Test
    @DisplayName("목록 DTO 변환 시 주문 상품을 로딩하지 않는다")
    void mapsOrderListWithoutAdditionalQueries() {
        createOrder(member, 1);
        createOrder(member, 2);
        createOrder(member, 3);

        clearPersistenceContext();
        statistics.clear();

        Page<Order> result =
                orderRepository.findAllByMember_Id(
                        member.getId(),
                        pageRequest(0, 2)
                );

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getTotalElements()).isEqualTo(3);

        // 목록 조회 SQL 1회 + 전체 건수 조회 SQL 1회
        assertThat(statistics.getPrepareStatementCount())
                .isEqualTo(2L);

        assertThat(result.getContent())
                .allSatisfy(order ->
                        assertThat(
                                Hibernate.isInitialized(
                                        order.getOrderItems()
                                )
                        ).isFalse()
                );

        var responses = result.getContent()
                .stream()
                .map(OrderSummaryResponse::from)
                .toList();

        assertThat(responses).hasSize(2);

        assertThat(statistics.getPrepareStatementCount())
                .isEqualTo(2L);

        assertThat(result.getContent())
                .allSatisfy(order ->
                        assertThat(
                                Hibernate.isInitialized(
                                        order.getOrderItems()
                                )
                        ).isFalse()
                );
    }

    // 11. 주문 당시 가격 및 총 금액 DB 저장 확인
    @Test
    @DisplayName("교재 수정 및 판매 중지 후에도 저장된 주문 금액을 유지한다")
    void preservesPersistedOrderPrices() {
        Order order = createOrder(member, 2);

        Long orderId = order.getId();

        book.updateDetails(
                "Spring Boot 실전 입문 개정판",
                book.getAuthor(),
                book.getPublisher(),
                book.getIsbn(),
                book.getCategory(),
                book.getDescription(),
                40000,
                book.getImageUrl()
        );

        book.deactivate();

        clearPersistenceContext();

        Number storedTotalPrice = (Number)
                entityManager.createNativeQuery("""
                        SELECT total_price
                        FROM orders
                        WHERE order_id = :orderId
                        """)
                        .setParameter("orderId", orderId)
                        .getSingleResult();

        assertThat(storedTotalPrice.intValue())
                .isEqualTo(64000);

        Order found = orderRepository.findDetailById(orderId)
                .orElseThrow();

        OrderDetailResponse response =
                OrderDetailResponse.from(found);

        assertThat(response.totalPrice()).isEqualTo(64000);
        assertThat(response.items()).hasSize(1);

        OrderDetailResponse.Item item =
                response.items().get(0);

        assertThat(item.title())
                .isEqualTo("Spring Boot 실전 입문 개정판");

        assertThat(item.quantity()).isEqualTo(2);
        assertThat(item.orderPrice()).isEqualTo(32000);

        assertThat(found.getOrderItems().get(0).getBook().getPrice())
                .isEqualTo(40000);

        assertThat(found.getOrderItems().get(0).getBook().getStatus())
                .isEqualTo(Book.Status.INACTIVE);
    }
}
