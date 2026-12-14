package com.stacktion.textbook.review.repository;

import static org.assertj.core.api.Assertions.assertThat;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.stacktion.textbook.book.entity.Book;

import com.stacktion.textbook.global.config.JpaAuditingConfig;

import com.stacktion.textbook.member.entity.Member;

import com.stacktion.textbook.order.entity.Order;

import com.stacktion.textbook.order.entity.OrderItem;

import com.stacktion.textbook.order.entity.OrderStatus;

import com.stacktion.textbook.review.entity.Review;

import jakarta.persistence.EntityManager;
import java.util.Locale;
import java.time.LocalDateTime;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import com.stacktion.textbook.review.dto.PublicReviewResponse;
import com.stacktion.textbook.review.dto.MyReviewResponse;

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

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:reviewtest;MODE=MySQL;DATABASE_TO_LOWER=TRUE",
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

class ReviewRepositoryTest {
    @Autowired
    private ReviewRepository reviewRepository;
    @Autowired
    private EntityManager entityManager;
    private static final PageRequest PAGEABLE = PageRequest.of(
            0, 20,
            Sort.by(
                    Sort.Order.desc("createdAt"),
                    Sort.Order.desc("id")
            )
    );
    // 테스트용 회원 생성
    private Member createMember(String email) {
        Member member = new Member(
                email, "test-password", "테스트 회원", "USER"
        );
        entityManager.persist(member);
        return member;
    }
    // 테스트용 교재 생성
    private Book createBook(String title, Book.Status status) {
        Book book = new Book(
                title,
                "테스트 저자",
                "테스트 출판사",
                null,
                "BACKEND",
                "테스트 설명",
                28000,
                status == Book.Status.SOLD_OUT ? 0 : 10,
                null,
                status
        );
        entityManager.persist(book);
        return book;
    }
    // 테스트용 주문 상품 생성
    private OrderItem createOrderItem(
            Member member,
            Book book,
            OrderStatus status
    ) {
        Order order = Order.create(member);
        order.addItem(book, 1);
        if (status == OrderStatus.PAID) {
            order.markPaid();
        } else if (status == OrderStatus.CANCELLED) {
            order.markPaid();
            order.markCancelled();
        }
        entityManager.persist(order);
        entityManager.flush();
        return order.getOrderItems().get(0);
    }
    // 테스트용 리뷰 저장
    private Review createReview(
            Member member,
            Book book,
            OrderStatus status,
            int rating
    ) {
        OrderItem orderItem = createOrderItem(
                member, book, status
        );
        return reviewRepository.saveAndFlush(
                Review.create(orderItem, rating, "테스트 리뷰")
        );
    }
    // 공개 리뷰 목록 조회
    private Page<Review> findPublicReviews(Long bookId) {
        return reviewRepository.findPublicReviews(
                bookId,
                Book.Status.INACTIVE,
                OrderStatus.PAID,
                PAGEABLE
        );
    }
    // 별점 집계
    private ReviewRepository.RatingSummary findRatingSummary(
            Long bookId
    ) {
        return reviewRepository.findRatingSummary(
                bookId,
                Book.Status.INACTIVE,
                OrderStatus.PAID
        );
    }
    // Entity 검증을 우회하여 DB CHECK 제약조건 검증 (H2 SQLState 23513)
    private void assertRatingCheckViolation(int rating) {
        Member member = createMember("check@test.com");
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        OrderItem item = createOrderItem(
                member, book, OrderStatus.PAID
        );
        assertThatThrownBy(() ->
                entityManager.createNativeQuery("""
                        INSERT INTO reviews (
                            book_id, member_id, order_item_id,
                            rating, content, created_at, updated_at
                        )
                        VALUES (
                            :bookId, :memberId, :orderItemId,
                            :rating, '테스트 리뷰',
                            CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
                        )
                        """)
                        .setParameter("bookId", book.getId())
                        .setParameter("memberId", member.getId())
                        .setParameter("orderItemId", item.getId())
                        .setParameter("rating", rating)
                        .executeUpdate()
        ).isInstanceOfSatisfying(
                ConstraintViolationException.class,
                exception -> assertThat(exception.getSQLState())
                        .isEqualTo("23513")
        );
    }
    // 01. 리뷰 저장 및 연관관계
    @Test
    @DisplayName("리뷰 저장 및 주문 상품·회원·교재 연관관계 확인")
    void savesReview() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        Review review = createReview(
                member, book, OrderStatus.PAID, 5
        );
        Long reviewId = review.getId();
        Long orderItemId = review.getOrderItem().getId();
        entityManager.clear();
        Review saved = reviewRepository.findById(reviewId)
                .orElseThrow();
        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getMember().getId()).isEqualTo(member.getId());
        assertThat(saved.getBook().getId()).isEqualTo(book.getId());
        assertThat(saved.getOrderItem().getId()).isEqualTo(orderItemId);
        assertThat(saved.getRating()).isEqualTo(5);
        assertThat(saved.getContent()).isEqualTo("테스트 리뷰");
    }
    // 02. 생성 및 수정 시간
    @Test
    @DisplayName("리뷰 생성 및 수정 시간 자동 기록")
    void auditingFields() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        Review review = createReview(
                member, book, OrderStatus.PAID, 5
        );
        assertThat(review.getCreatedAt()).isNotNull();
        assertThat(review.getUpdatedAt()).isNotNull();
    }
    // 03. 리뷰 작성 여부 확인
    @Test
    @DisplayName("리뷰가 작성된 주문 상품은 true 반환")
    void existsByReviewedOrderItem() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        Review review = createReview(
                member, book, OrderStatus.PAID, 5
        );
        assertThat(reviewRepository.existsByOrderItem_Id(
                review.getOrderItem().getId()
        )).isTrue();
    }
    // 04. 리뷰 미작성 주문 상품
    @Test
    @DisplayName("리뷰가 작성되지 않은 주문 상품은 false 반환")
    void doesNotExistByUnreviewedOrderItem() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        OrderItem item = createOrderItem(
                member, book, OrderStatus.PAID
        );
        assertThat(reviewRepository.existsByOrderItem_Id(
                item.getId()
        )).isFalse();
    }
    // 05. 주문 상품 중복 리뷰
    @Test
    @DisplayName("동일 주문 상품의 중복 리뷰 저장 거부")
    void rejectsDuplicateReview() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        OrderItem item = createOrderItem(
                member, book, OrderStatus.PAID
        );
        reviewRepository.saveAndFlush(
                Review.create(item, 5, "첫 번째 리뷰")
        );
        assertThatThrownBy(() ->
                reviewRepository.saveAndFlush(
                        Review.create(item, 4, "중복 리뷰")
                )
        ).isInstanceOfSatisfying(DataIntegrityViolationException.class, e -> {
            Throwable cause = e;
            while (cause != null && !(cause instanceof ConstraintViolationException)) {
                cause = cause.getCause();
            }
            assertThat(cause).isInstanceOf(ConstraintViolationException.class);
            String name = ((ConstraintViolationException) cause).getConstraintName();
            assertThat(name).isNotNull();
            assertThat(name.toLowerCase(Locale.ROOT)).contains("uk_reviews_order_item");
        });
    }
    // 06. 동일 교재 재구매
    @Test
    @DisplayName("동일 회원의 동일 교재 재구매는 별도 리뷰 작성 가능")
    void allowsReviewForRepurchase() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        Review first = createReview(
                member, book, OrderStatus.PAID, 5
        );
        Review second = createReview(
                member, book, OrderStatus.PAID, 4
        );
        assertThat(first.getOrderItem().getId())
                .isNotEqualTo(second.getOrderItem().getId());
        assertThat(findPublicReviews(book.getId()).getTotalElements())
                .isEqualTo(2);
    }
    // 07. 교재별 공개 리뷰 조회
    @Test
    @DisplayName("요청한 교재의 리뷰만 공개 목록에 포함")
    void filtersByBook() {
        Member member = createMember("user@test.com");
        Book target = createBook("Java 입문", Book.Status.ON_SALE);
        Book other = createBook("SQL 입문", Book.Status.ON_SALE);
        Review expected = createReview(
                member, target, OrderStatus.PAID, 5
        );
        createReview(member, other, OrderStatus.PAID, 3);
        entityManager.clear();
        Page<Review> result = findPublicReviews(target.getId());
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent())
                .extracting(Review::getId)
                .containsExactly(expected.getId());
    }
    // 08. 결제 대기 주문 제외
    @Test
    @DisplayName("결제 대기 주문의 리뷰는 공개 목록에서 제외")
    void excludesPendingPayment() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        createReview(member, book, OrderStatus.PENDING_PAYMENT, 5);
        assertThat(findPublicReviews(book.getId()).getContent())
                .isEmpty();
    }
    // 09. 취소 주문 제외
    @Test
    @DisplayName("취소된 주문의 리뷰는 공개 목록에서 제외")
    void excludesCancelledOrder() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        createReview(member, book, OrderStatus.CANCELLED, 5);
        assertThat(findPublicReviews(book.getId()).getContent())
                .isEmpty();
    }
    // 10. 판매 중지 교재 제외
    @Test
    @DisplayName("판매 중지 교재의 리뷰는 공개 목록에서 제외")
    void excludesInactiveBook() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.INACTIVE);
        createReview(member, book, OrderStatus.PAID, 5);
        assertThat(findPublicReviews(book.getId()).getContent())
                .isEmpty();
    }
    // 11. 품절 교재 포함
    @Test
    @DisplayName("품절 교재의 결제 완료 리뷰는 공개 목록에 포함")
    void includesSoldOutBook() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.SOLD_OUT);
        Review review = createReview(
                member, book, OrderStatus.PAID, 5
        );
        assertThat(findPublicReviews(book.getId()).getContent())
                .extracting(Review::getId)
                .containsExactly(review.getId());
    }
    // 12. 공개 리뷰 상세 조회
    @Test
    @DisplayName("결제 완료 주문의 공개 리뷰 상세 조회")
    void findsPublicReviewDetail() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        Review review = createReview(
                member, book, OrderStatus.PAID, 5
        );
        entityManager.clear();
        assertThat(reviewRepository.findPublicReviewById(
                review.getId(),
                Book.Status.INACTIVE,
                OrderStatus.PAID
        )).isPresent();
    }
    // 13. 취소 주문 리뷰 상세 조회 제외
    @Test
    @DisplayName("취소된 주문의 리뷰는 공개 상세 조회 불가")
    void excludesCancelledReviewDetail() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        Review review = createReview(
                member, book, OrderStatus.CANCELLED, 5
        );
        assertThat(reviewRepository.findPublicReviewById(
                review.getId(),
                Book.Status.INACTIVE,
                OrderStatus.PAID
        )).isEmpty();
    }
    // 14. 판매 중지 교재 리뷰 상세 조회 제외
    @Test
    @DisplayName("판매 중지 교재의 리뷰는 공개 상세 조회 불가")
    void excludesInactiveReviewDetail() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.INACTIVE);
        Review review = createReview(
                member, book, OrderStatus.PAID, 5
        );
        assertThat(reviewRepository.findPublicReviewById(
                review.getId(),
                Book.Status.INACTIVE,
                OrderStatus.PAID
        )).isEmpty();
    }
    // 15. 존재하지 않는 리뷰
    @Test
    @DisplayName("존재하지 않는 리뷰는 빈 결과 반환")
    void returnsEmptyForMissingReview() {
        assertThat(reviewRepository.findPublicReviewById(
                Long.MAX_VALUE,
                Book.Status.INACTIVE,
                OrderStatus.PAID
        )).isEmpty();
    }
    // 16. 본인 리뷰 조회
    @Test
    @DisplayName("본인이 작성한 리뷰만 조회")
    void findsOnlyMyReviews() {
        Member owner = createMember("owner@test.com");
        Member other = createMember("other@test.com");
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        Review expected = createReview(
                owner, book, OrderStatus.PAID, 5
        );
        createReview(other, book, OrderStatus.PAID, 3);
        Page<Review> result = reviewRepository.findMyReviews(
                owner.getId(), PAGEABLE
        );
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent())
                .extracting(Review::getId)
                .containsExactly(expected.getId());
    }
    // 17. 비공개 리뷰의 본인 조회
    @Test
    @DisplayName("본인 리뷰 목록에는 취소 주문 및 판매 중지 교재 리뷰 포함")
    void includesHiddenReviewsInMyReviews() {
        Member member = createMember("user@test.com");
        Book active = createBook("Java 입문", Book.Status.ON_SALE);
        Book inactive = createBook("SQL 입문", Book.Status.INACTIVE);
        Review cancelled = createReview(
                member, active, OrderStatus.CANCELLED, 5
        );
        Review hidden = createReview(
                member, inactive, OrderStatus.PAID, 4
        );
        Page<Review> result = reviewRepository.findMyReviews(
                member.getId(), PAGEABLE
        );
        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getContent())
                .extracting(Review::getId)
                .containsExactlyInAnyOrder(
                        cancelled.getId(), hidden.getId()
                );
    }
    // 18. 본인 리뷰 없음
    @Test
    @DisplayName("작성한 리뷰가 없는 회원은 빈 목록 반환")
    void returnsEmptyMyReviews() {
        Member member = createMember("user@test.com");
        Page<Review> result = reviewRepository.findMyReviews(
                member.getId(), PAGEABLE
        );
        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
        assertThat(result.getTotalPages()).isZero();
    }
    // 19. 수정 및 삭제 대상 조회
    @Test
    @DisplayName("비공개 리뷰도 수정 및 삭제 대상 조회 가능")
    void findsHiddenReviewForModification() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.INACTIVE);
        Review review = createReview(
                member, book, OrderStatus.CANCELLED, 5
        );
        entityManager.clear();
        assertThat(reviewRepository.findReviewForModification(
                review.getId()
        )).isPresent();
    }
    // 20. 존재하지 않는 수정 대상
    @Test
    @DisplayName("존재하지 않는 수정 및 삭제 대상은 빈 결과 반환")
    void returnsEmptyModificationTarget() {
        assertThat(reviewRepository.findReviewForModification(
                Long.MAX_VALUE
        )).isEmpty();
    }
    // 21. 평균 별점 및 리뷰 수
    @Test
    @DisplayName("교재별 평균 별점과 리뷰 수 집계")
    void calculatesRatingSummary() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        createReview(member, book, OrderStatus.PAID, 5);
        createReview(member, book, OrderStatus.PAID, 4);
        createReview(member, book, OrderStatus.PAID, 3);
        ReviewRepository.RatingSummary result =
                findRatingSummary(book.getId());
        assertThat(result.getAverageRating()).isEqualTo(4.0);
        assertThat(result.getReviewCount()).isEqualTo(3L);
    }
    // 22. 리뷰 없는 교재 집계
    @Test
    @DisplayName("리뷰가 없으면 평균 별점 null 및 리뷰 수 0 반환")
    void returnsEmptyRatingSummary() {
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        ReviewRepository.RatingSummary result =
                findRatingSummary(book.getId());
        assertThat(result.getAverageRating()).isNull();
        assertThat(result.getReviewCount()).isZero();
    }
    // 23. 집계 조건 검증
    @Test
    @DisplayName("별점 집계에서 다른 교재 및 미결제·취소 주문 제외")
    void excludesInvalidReviewsFromRatingSummary() {
        Member member = createMember("user@test.com");
        Book target = createBook("Java 입문", Book.Status.ON_SALE);
        Book other = createBook("SQL 입문", Book.Status.ON_SALE);
        createReview(member, target, OrderStatus.PAID, 5);
        createReview(member, target, OrderStatus.PENDING_PAYMENT, 1);
        createReview(member, target, OrderStatus.CANCELLED, 1);
        createReview(member, other, OrderStatus.PAID, 2);
        ReviewRepository.RatingSummary result =
                findRatingSummary(target.getId());
        assertThat(result.getAverageRating()).isEqualTo(5.0);
        assertThat(result.getReviewCount()).isEqualTo(1L);
    }
    // 24. 판매 중지 교재 집계 제외
    @Test
    @DisplayName("판매 중지 교재의 리뷰는 별점 집계에서 제외")
    void excludesInactiveBookFromRatingSummary() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.INACTIVE);
        createReview(member, book, OrderStatus.PAID, 5);
        ReviewRepository.RatingSummary result =
                findRatingSummary(book.getId());
        assertThat(result.getAverageRating()).isNull();
        assertThat(result.getReviewCount()).isZero();
    }
    // 25. 주문 상태 변경과 데이터 정합성
    @Test
    @DisplayName("주문 취소 후 공개 리뷰와 별점 집계에서 제외되지만 원본은 보존")
    void preservesReviewAfterOrderCancellation() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        Review retained = createReview(
                member, book, OrderStatus.PAID, 3
        );
        Review cancelled = createReview(
                member, book, OrderStatus.PAID, 5
        );
        assertThat(findPublicReviews(book.getId()).getTotalElements())
                .isEqualTo(2);
        assertThat(findRatingSummary(book.getId()).getAverageRating())
                .isEqualTo(4.0);
        cancelled.getOrderItem().getOrder().markCancelled();
        entityManager.flush();
        entityManager.clear();
        Page<Review> publicReviews = findPublicReviews(book.getId());
        ReviewRepository.RatingSummary summary =
                findRatingSummary(book.getId());
        assertThat(publicReviews.getContent())
                .extracting(Review::getId)
                .containsExactly(retained.getId());
        assertThat(summary.getAverageRating()).isEqualTo(3.0);
        assertThat(summary.getReviewCount()).isEqualTo(1L);
        assertThat(reviewRepository.findById(cancelled.getId()))
                .isPresent();
        assertThat(reviewRepository.findMyReviews(
                member.getId(), PAGEABLE
        ).getTotalElements()).isEqualTo(2);
        assertThat(reviewRepository.findPublicReviewById(
                cancelled.getId(),
                Book.Status.INACTIVE,
                OrderStatus.PAID
        )).isEmpty();
    }
    // 26. 교재 판매 상태 변경
    @Test
    @DisplayName("판매 중지 전환 후 공개 리뷰와 별점 집계에서 제외")
    void hidesReviewsAfterBookDeactivation() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        Review review = createReview(
                member, book, OrderStatus.PAID, 5
        );
        assertThat(findPublicReviews(book.getId()).getTotalElements())
                .isEqualTo(1);
        book.deactivate();
        entityManager.flush();
        entityManager.clear();
        assertThat(findPublicReviews(book.getId()).getContent())
                .isEmpty();
        assertThat(findRatingSummary(book.getId()).getAverageRating())
                .isNull();
        assertThat(findRatingSummary(book.getId()).getReviewCount())
                .isZero();
        assertThat(reviewRepository.findById(review.getId()))
                .isPresent();
    }
    // 27. 공개 리뷰 페이징
    @Test
    @DisplayName("공개 리뷰 최신순 정렬 및 페이징 정보 확인")
    void paginatesPublicReviews() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        Review first = createReview(
                member, book, OrderStatus.PAID, 1
        );
        Review second = createReview(
                member, book, OrderStatus.PAID, 2
        );
        Review third = createReview(
                member, book, OrderStatus.PAID, 3
        );
        createReview(member, book, OrderStatus.CANCELLED, 5);
        Sort sort = PAGEABLE.getSort();
        Page<Review> firstPage = reviewRepository.findPublicReviews(
                book.getId(),
                Book.Status.INACTIVE,
                OrderStatus.PAID,
                PageRequest.of(0, 2, sort)
        );
        Page<Review> lastPage = reviewRepository.findPublicReviews(
                book.getId(),
                Book.Status.INACTIVE,
                OrderStatus.PAID,
                PageRequest.of(1, 2, sort)
        );
        assertThat(firstPage.getTotalElements()).isEqualTo(3);
        assertThat(firstPage.getTotalPages()).isEqualTo(2);
        assertThat(firstPage.isFirst()).isTrue();
        assertThat(firstPage.isLast()).isFalse();
        assertThat(firstPage.getContent())
                .extracting(Review::getId)
                .containsExactly(third.getId(), second.getId());
        assertThat(lastPage.isLast()).isTrue();
        assertThat(lastPage.getContent())
                .extracting(Review::getId)
                .containsExactly(first.getId());
    }
    // 28. 본인 리뷰 페이징
    @Test
    @DisplayName("본인 리뷰 목록의 페이징 및 전체 개수 확인")
    void paginatesMyReviews() {
        Member member = createMember("user@test.com");
        Member other = createMember("other@test.com");
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        createReview(member, book, OrderStatus.PAID, 5);
        createReview(member, book, OrderStatus.CANCELLED, 4);
        createReview(member, book, OrderStatus.PAID, 3);
        createReview(other, book, OrderStatus.PAID, 5);
        Page<Review> result = reviewRepository.findMyReviews(
                member.getId(),
                PageRequest.of(0, 2, PAGEABLE.getSort())
        );
        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getTotalPages()).isEqualTo(2);
    }
    // 29. 리뷰 수정 및 집계 반영
    @Test
    @DisplayName("리뷰 수정 후 변경된 별점과 내용이 DB 및 집계에 반영")
    void updatesReviewAndRatingSummary() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        Review review = createReview(
                member, book, OrderStatus.PAID, 5
        );
        review.update(3, "수정된 리뷰");
        entityManager.flush();
        entityManager.clear();
        Review updated = reviewRepository.findById(review.getId())
                .orElseThrow();
        assertThat(updated.getRating()).isEqualTo(3);
        assertThat(updated.getContent()).isEqualTo("수정된 리뷰");
        assertThat(findRatingSummary(book.getId()).getAverageRating())
                .isEqualTo(3.0);
    }
    // 30. 리뷰 삭제 및 집계 반영
    @Test
    @DisplayName("리뷰 삭제 후 공개 목록 및 별점 집계에 반영")
    void deletesReviewAndUpdatesSummary() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        Review review = createReview(
                member, book, OrderStatus.PAID, 5
        );
        Long reviewId = review.getId();
        Long orderItemId = review.getOrderItem().getId();
        reviewRepository.delete(review);
        reviewRepository.flush();
        entityManager.clear();
        assertThat(reviewRepository.findById(reviewId)).isEmpty();
        assertThat(reviewRepository.existsByOrderItem_Id(orderItemId))
                .isFalse();
        assertThat(findPublicReviews(book.getId()).getContent())
                .isEmpty();
        assertThat(findRatingSummary(book.getId()).getAverageRating())
                .isNull();
        assertThat(findRatingSummary(book.getId()).getReviewCount())
                .isZero();
    }
    // 31. 별점 하한 DB CHECK
    @Test
    @DisplayName("DB CHECK는 별점 0 저장을 거부")
    void rejectsRatingBelowMinimum() {
        assertRatingCheckViolation(0);
    }
    // 32. 별점 상한 DB CHECK
    @Test
    @DisplayName("DB CHECK는 별점 6 저장을 거부")
    void rejectsRatingAboveMaximum() {
        assertRatingCheckViolation(6);
    }
    // 33. 별점 경계값
    @Test
    @DisplayName("최소 별점 1과 최대 별점 5 저장 가능")
    void allowsRatingBoundaryValues() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        Review minimum = createReview(
                member, book, OrderStatus.PAID, 1
        );
        Review maximum = createReview(
                member, book, OrderStatus.PAID, 5
        );
        entityManager.clear();
        assertThat(reviewRepository.findById(minimum.getId())
                .orElseThrow().getRating()).isEqualTo(1);
        assertThat(reviewRepository.findById(maximum.getId())
                .orElseThrow().getRating()).isEqualTo(5);
    }


    private Statistics statistics() {
        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManager.getEntityManagerFactory()
                .unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        return statistics;
    }

    // 34. 공개 리뷰 조회 쿼리 수
    @Test
    @DisplayName("공개 리뷰 목록과 count 쿼리 2회 및 DTO 변환 추가 쿼리 없음")
    void publicReviewQueryCount() {
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        for (int i = 0; i < 3; i++) {
            createReview(createMember("user" + i + "@test.com"),
                    book, OrderStatus.PAID, 5);
        }
        Statistics stats = statistics();
        Page<Review> result = reviewRepository.findPublicReviews(
                book.getId(), Book.Status.INACTIVE, OrderStatus.PAID,
                PageRequest.of(0, 2, PAGEABLE.getSort()));
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(stats.getPrepareStatementCount()).isEqualTo(2L);
        assertThat(result.map(PublicReviewResponse::from).getContent())
                .hasSize(2).allSatisfy(dto ->
                        assertThat(dto.authorName()).isEqualTo("테*****"));
        assertThat(stats.getPrepareStatementCount()).isEqualTo(2L);
    }

    // 35. 본인 리뷰 조회 쿼리 수
    @Test
    @DisplayName("본인 리뷰 목록과 count 쿼리 2회 및 DTO 변환 추가 쿼리 없음")
    void myReviewQueryCount() {
        Member member = createMember("user@test.com");
        for (int i = 0; i < 3; i++) {
            createReview(member, createBook("교재 " + i, Book.Status.ON_SALE),
                    OrderStatus.PAID, 5);
        }
        Statistics stats = statistics();
        Page<Review> result = reviewRepository.findMyReviews(member.getId(),
                PageRequest.of(0, 2, PAGEABLE.getSort()));
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(stats.getPrepareStatementCount()).isEqualTo(2L);
        assertThat(result.map(MyReviewResponse::from).getContent())
                .hasSize(2).allSatisfy(dto ->
                        assertThat(dto.bookTitle()).startsWith("교재 "));
        assertThat(stats.getPrepareStatementCount()).isEqualTo(2L);
    }

    // 36. 수정 대상 연관 데이터 로딩
    @Test
    @DisplayName("영속성 컨텍스트 분리 후 수정 대상의 연관 데이터 접근 가능")
    void accessesDetachedModificationTarget() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        Review review = createReview(member, book, OrderStatus.PAID, 5);
        Statistics stats = statistics();
        Review loaded = reviewRepository.findReviewForModification(review.getId())
                .orElseThrow();
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1L);
        entityManager.clear();
        assertThat(loaded.getMember().getId()).isEqualTo(member.getId());
        assertThat(loaded.getMember().getName()).isEqualTo("테스트 회원");
        assertThat(loaded.getBook().getTitle()).isEqualTo("Java 입문");
        assertThat(loaded.getOrderItem().getOrder().getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1L);
    }

    // 37. 생성 시간 동률 정렬
    @Test
    @DisplayName("생성 시간이 동일한 리뷰는 ID 내림차순으로 정렬")
    void sortsEqualCreatedAtById() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        Review first = createReview(member, book, OrderStatus.PAID, 5);
        Review second = createReview(member, book, OrderStatus.PAID, 4);
        LocalDateTime sameTime = LocalDateTime.of(2026, 12, 1, 12, 0);
        entityManager.flush();
        entityManager.createNativeQuery("UPDATE reviews SET created_at = :time WHERE book_id = :id")
                .setParameter("time", sameTime)
                .setParameter("id", book.getId()).executeUpdate();
        entityManager.clear();
        Page<Review> result = findPublicReviews(book.getId());
        assertThat(result.getContent()).extracting(Review::getCreatedAt)
                .containsExactly(sameTime, sameTime);
        assertThat(result.getContent()).extracting(Review::getId)
                .containsExactly(second.getId(), first.getId());
    }

    // 38. 범위 밖 페이지
    @Test
    @DisplayName("범위 밖 공개 및 본인 리뷰 페이지는 빈 목록과 전체 개수 반환")
    void returnsEmptyOutOfRangePages() {
        Member member = createMember("user@test.com");
        Book book = createBook("Java 입문", Book.Status.ON_SALE);
        createReview(member, book, OrderStatus.PAID, 5);
        PageRequest request = PageRequest.of(3, 2, PAGEABLE.getSort());
        Page<Review> publicPage = reviewRepository.findPublicReviews(
                book.getId(), Book.Status.INACTIVE, OrderStatus.PAID, request);
        Page<Review> myPage = reviewRepository.findMyReviews(member.getId(), request);
        for (Page<Review> page : java.util.List.of(publicPage, myPage)) {
            assertThat(page.getContent()).isEmpty();
            assertThat(page.getTotalElements()).isEqualTo(1);
            assertThat(page.getTotalPages()).isEqualTo(1);
            assertThat(page.getNumber()).isEqualTo(3);
        }
    }
}
