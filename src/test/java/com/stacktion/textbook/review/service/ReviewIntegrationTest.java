package com.stacktion.textbook.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.member.repository.MemberRepository;
import com.stacktion.textbook.order.dto.OrderCreateRequest;
import com.stacktion.textbook.order.dto.OrderItemRequest;
import com.stacktion.textbook.order.dto.OrderResponse;
import com.stacktion.textbook.order.service.OrderService;
import com.stacktion.textbook.order.service.OrderPaymentService;
import com.stacktion.textbook.review.dto.MyReviewResponse;
import com.stacktion.textbook.review.dto.PublicReviewResponse;
import com.stacktion.textbook.review.dto.ReviewCreateRequest;
import com.stacktion.textbook.review.dto.ReviewResponse;
import com.stacktion.textbook.review.dto.ReviewRatingResponse;
import com.stacktion.textbook.review.repository.ReviewRepository;

import jakarta.persistence.EntityManager;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 주문·결제·리뷰 서비스 통합 테스트.
 *
 * 실제 서비스와 H2 DB를 사용하며,
 * 각 서비스의 트랜잭션 경계와 커밋 결과를 검증한다.
 *
 * 동시성 검증을 위해 클래스 수준의
 * @Transactional은 적용하지 않는다.
 */
@SpringBootTest(properties = "spring.jpa.show-sql=false")
class ReviewIntegrationTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderPaymentService orderPaymentService;

    @Autowired
    private ReviewService reviewService;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private static final int BOOK_PRICE = 28000;
    private static final int INITIAL_STOCK = 10;
    private static final int CONCURRENT_REQUESTS = 10;

    private static final PageRequest PAGEABLE =
            PageRequest.of(
                    0,
                    20,
                    Sort.by(
                            Sort.Order.desc("createdAt"),
                            Sort.Order.desc("id")
                    )
            );

    private Long memberId;
    private Long bookId;
    private Long orderId;
    private Long orderItemId;

    @BeforeEach
    void setUp() {

        Member member = memberRepository.save(
                Member.builder()
                        .email("review-it-" + UUID.randomUUID()
                                + "@test.com")
                        .password("test-password")
                        .name("리뷰 통합 테스트 회원")
                        .build()
        );

        memberId = member.getId();

        Book book = bookRepository.save(
                new Book(
                        "리뷰 통합 테스트 교재",
                        "테스트 저자",
                        "테스트 출판사",
                        null,
                        "BACKEND",
                        "테스트 설명",
                        BOOK_PRICE,
                        INITIAL_STOCK,
                        null,
                        null
                )
        );

        bookId = book.getId();

        OrderResponse order = createOrder();

        orderId = order.orderId();
        orderItemId = findOrderItemId(orderId);
    }

    @AfterEach
    void cleanUp() {

        transactionTemplate.executeWithoutResult(status -> {

            if (memberId == null) {
                return;
            }

            // 리뷰 삭제
            entityManager.createQuery(
                            """
                            DELETE FROM Review r
                            WHERE r.member.id = :memberId
                            """
                    )
                    .setParameter("memberId", memberId)
                    .executeUpdate();

            // 장바구니 상품 삭제
            entityManager.createQuery(
                            """
                            DELETE FROM CartItem ci
                            WHERE ci.cart.id IN (
                                SELECT c.id
                                FROM Cart c
                                WHERE c.member.id = :memberId
                            )
                            """
                    )
                    .setParameter("memberId", memberId)
                    .executeUpdate();

            // 장바구니 삭제
            entityManager.createQuery(
                            """
                            DELETE FROM Cart c
                            WHERE c.member.id = :memberId
                            """
                    )
                    .setParameter("memberId", memberId)
                    .executeUpdate();

            // 주문 상품 삭제
            entityManager.createQuery(
                            """
                            DELETE FROM OrderItem oi
                            WHERE oi.order.member.id = :memberId
                            """
                    )
                    .setParameter("memberId", memberId)
                    .executeUpdate();

            // 주문 삭제
            entityManager.createQuery(
                            """
                            DELETE FROM Order o
                            WHERE o.member.id = :memberId
                            """
                    )
                    .setParameter("memberId", memberId)
                    .executeUpdate();

            if (bookId != null) {
                bookRepository.deleteById(bookId);
            }

            memberRepository.deleteById(memberId);
        });
    }

    // =========================================================
    // 공통 테스트 도우미
    // =========================================================

    private OrderResponse createOrder() {

        return orderService.createOrder(
                memberId,
                new OrderCreateRequest(
                        List.of(new OrderItemRequest(bookId, 1))
                )
        );
    }

    private Long findOrderItemId(Long targetOrderId) {

        return transactionTemplate.execute(status ->
                entityManager.createQuery(
                                """
                                SELECT oi.id
                                FROM OrderItem oi
                                WHERE oi.order.id = :orderId
                                AND oi.book.id = :bookId
                                """,
                                Long.class
                        )
                        .setParameter("orderId", targetOrderId)
                        .setParameter("bookId", bookId)
                        .getSingleResult()
        );
    }

    private void payOrder() {
        payOrder(orderId);
    }

    private void payOrder(Long targetOrderId) {

        OrderResponse paid = orderPaymentService.payOrder(
                memberId,
                targetOrderId,
                BOOK_PRICE
        );

        assertThat(paid.status()).isEqualTo("PAID");
    }

    private ReviewResponse createReview(int rating, String content) {

        return createReview(orderItemId, rating, content);
    }

    private ReviewResponse createReview(
            Long targetOrderItemId,
            int rating,
            String content
    ) {

        return reviewService.createReview(
                bookId,
                memberId,
                new ReviewCreateRequest(
                        targetOrderItemId,
                        rating,
                        content
                )
        );
    }

    private long countReviewsForOrderItem() {
        return countReviewsForOrderItem(orderItemId);
    }

    private long countReviewsForOrderItem(Long targetOrderItemId) {

        return transactionTemplate.execute(status ->
                entityManager.createQuery(
                                """
                                SELECT COUNT(r)
                                FROM Review r
                                WHERE r.orderItem.id = :orderItemId
                                """,
                                Long.class
                        )
                        .setParameter("orderItemId", targetOrderItemId)
                        .getSingleResult()
        );
    }

    private void assertRatingSummary(
            long expectedCount,
            Double expectedAverage
    ) {

        ReviewRatingResponse summary =
                reviewService.getRatingSummary(bookId);

        assertThat(summary.reviewCount())
                .isEqualTo(expectedCount);

        assertThat(summary.averageRating())
                .isEqualTo(expectedAverage);
    }

    // =========================================================
    // IT-01. 결제 전 리뷰 작성 제한
    // =========================================================

    @Test
    @DisplayName("IT-01. 결제대기 주문의 리뷰 작성 거부 및 미저장 확인")
    void rejectsReviewBeforePayment() {

        assertThatThrownBy(() ->
                createReview(5, "결제 전 리뷰")
        ).isInstanceOfSatisfying(
                CustomException.class,
                exception -> assertThat(exception.getErrorCode())
                        .isEqualTo(ErrorCode.PURCHASE_REQUIRED)
        );

        assertThat(countReviewsForOrderItem()).isZero();

        assertThat(
                reviewService.getPublicReviews(bookId, PAGEABLE)
                        .getTotalElements()
        ).isZero();

        assertRatingSummary(0, null);
    }

    // =========================================================
    // IT-02. 주문·결제·리뷰 등록 및 조회
    // =========================================================

    @Test
    @DisplayName("IT-02. 결제 완료 후 리뷰 저장 및 공개·본인 조회와 별점 집계 확인")
    void createsReviewAfterPayment() {

        payOrder();

        ReviewResponse created =
                createReview(5, "교재 내용이 유익합니다.");

        assertThat(created.reviewId()).isNotNull();
        assertThat(created.bookId()).isEqualTo(bookId);
        assertThat(created.rating()).isEqualTo(5);
        assertThat(created.content())
                .isEqualTo("교재 내용이 유익합니다.");

        assertThat(countReviewsForOrderItem()).isEqualTo(1);

        assertThat(reviewRepository.existsById(created.reviewId()))
                .isTrue();

        assertThat(
                reviewService.getPublicReviews(bookId, PAGEABLE)
                        .getContent()
        ).extracting(PublicReviewResponse::reviewId)
                .containsExactly(created.reviewId());

        PublicReviewResponse detail =
                reviewService.getPublicReview(created.reviewId());

        assertThat(detail.reviewId())
                .isEqualTo(created.reviewId());

        assertThat(detail.rating()).isEqualTo(5);

        assertThat(
                reviewService.getMyReviews(memberId, PAGEABLE)
                        .getContent()
        ).anySatisfy(review ->
                assertThat(review.reviewId())
                        .isEqualTo(created.reviewId())
        );

        assertRatingSummary(1, 5.0);
    }

    // =========================================================
    // IT-03. 동일 주문 상품의 순차 중복 리뷰 등록
    // =========================================================

    @Test
    @DisplayName("IT-03. 동일 주문 상품의 중복 리뷰 거부 및 최초 리뷰 보존")
    void rejectsDuplicateReview() {

        payOrder();

        ReviewResponse first =
                createReview(5, "최초 리뷰");

        assertThatThrownBy(() ->
                createReview(1, "중복 리뷰")
        ).isInstanceOfSatisfying(
                CustomException.class,
                exception -> assertThat(exception.getErrorCode())
                        .isEqualTo(ErrorCode.DUPLICATE_REVIEW)
        );

        assertThat(countReviewsForOrderItem()).isEqualTo(1);

        assertThat(reviewRepository.existsById(first.reviewId()))
                .isTrue();

        PublicReviewResponse detail =
                reviewService.getPublicReview(first.reviewId());

        assertThat(detail.rating()).isEqualTo(5);
        assertThat(detail.content()).isEqualTo("최초 리뷰");

        assertThat(
                reviewService.getPublicReviews(bookId, PAGEABLE)
                        .getContent()
        ).extracting(PublicReviewResponse::reviewId)
                .containsExactly(first.reviewId());

        assertRatingSummary(1, 5.0);
    }

    private enum RegistrationResult {
        SUCCESS,
        DUPLICATE
    }

    // =========================================================
    // IT-04. 동일 주문 상품의 동시 리뷰 등록
    // =========================================================

    @Test
    @DisplayName("IT-04. 동일 주문 상품 동시 리뷰 등록 10건 중 1건만 성공")
    void allowsOnlyOneConcurrentReview() throws Exception {

        payOrder();

        ExecutorService executor =
                Executors.newFixedThreadPool(CONCURRENT_REQUESTS);

        CountDownLatch ready =
                new CountDownLatch(CONCURRENT_REQUESTS);

        CountDownLatch start = new CountDownLatch(1);

        List<Future<RegistrationResult>> futures =
                new ArrayList<>();

        List<RegistrationResult> results =
                new ArrayList<>();

        try {

            for (int i = 0; i < CONCURRENT_REQUESTS; i++) {

                final int requestNumber = i + 1;

                futures.add(executor.submit(() -> {

                    ready.countDown();

                    if (!start.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException(
                                "동시 요청 시작 대기 시간 초과"
                        );
                    }

                    try {

                        // 각 스레드에서 독립 서비스 트랜잭션 실행
                        createReview(
                                5,
                                "동시 리뷰 요청 " + requestNumber
                        );

                        return RegistrationResult.SUCCESS;

                    } catch (CustomException exception) {

                        if (exception.getErrorCode()
                                == ErrorCode.DUPLICATE_REVIEW) {

                            return RegistrationResult.DUPLICATE;
                        }

                        // 예상하지 않은 예외는 테스트 실패로 처리
                        throw exception;
                    }
                }));
            }

            assertThat(ready.await(10, TimeUnit.SECONDS))
                    .as("모든 동시 요청 스레드 준비")
                    .isTrue();

            start.countDown();

            for (Future<RegistrationResult> future : futures) {

                results.add(
                        future.get(30, TimeUnit.SECONDS)
                );
            }

        } finally {

            start.countDown();
            executor.shutdownNow();

            assertThat(
                    executor.awaitTermination(
                            30, TimeUnit.SECONDS
                    )
            ).as("동시 요청 스레드 종료").isTrue();
        }

        long successCount = results.stream()
                .filter(result ->
                        result == RegistrationResult.SUCCESS)
                .count();

        long duplicateCount = results.stream()
                .filter(result ->
                        result == RegistrationResult.DUPLICATE)
                .count();

        // 사전 중복 검사와 DB 제약조건 중 어느 경로를
        // 거쳤는지와 무관하게 최종 데이터 정합성을 검증한다.
        assertThat(results).hasSize(CONCURRENT_REQUESTS);
        assertThat(successCount).isEqualTo(1);
        assertThat(duplicateCount)
                .isEqualTo(CONCURRENT_REQUESTS - 1);

        assertThat(countReviewsForOrderItem()).isEqualTo(1);

        assertThat(
                reviewService.getPublicReviews(bookId, PAGEABLE)
                        .getTotalElements()
        ).isEqualTo(1);

        assertThat(
                reviewService.getMyReviews(memberId, PAGEABLE)
                        .getTotalElements()
        ).isEqualTo(1);

        assertRatingSummary(1, 5.0);
    }

    // =========================================================
    // IT-05. 주문 취소 후 리뷰 및 별점 정합성
    // =========================================================

    @Test
    @DisplayName("IT-05. 결제완료 주문 취소 후 공개 리뷰·별점 제외 및 원본 보존")
    void excludesCancelledReviewAndPreservesOriginal() {

        // 첫 번째 주문: 취소 대상
        payOrder();

        ReviewResponse cancelledReview =
                createReview(5, "취소할 주문의 리뷰");

        // 두 번째 주문: 동일 교재 재구매
        OrderResponse secondOrder = createOrder();

        Long secondOrderId = secondOrder.orderId();
        Long secondOrderItemId = findOrderItemId(secondOrderId);

        assertThat(secondOrderItemId)
                .isNotEqualTo(orderItemId);

        payOrder(secondOrderId);

        ReviewResponse activeReview =
                createReview(
                        secondOrderItemId,
                        3,
                        "유지할 주문의 리뷰"
                );

        // 취소 전: 두 리뷰 모두 공개 및 집계 대상
        assertThat(
                reviewService.getPublicReviews(bookId, PAGEABLE)
                        .getTotalElements()
        ).isEqualTo(2);

        assertThat(
                reviewService.getPublicReviews(bookId, PAGEABLE)
                        .getContent()
        ).extracting(PublicReviewResponse::reviewId)
                .containsExactlyInAnyOrder(
                        cancelledReview.reviewId(),
                        activeReview.reviewId()
                );

        assertThat(
                reviewService.getPublicReview(
                        cancelledReview.reviewId()
                ).rating()
        ).isEqualTo(5);

        assertRatingSummary(2, 4.0);

        // 실제 주문 취소 서비스 호출
        OrderResponse cancelledOrder =
                orderPaymentService.cancelOrder(
                        memberId,
                        orderId,
                        "리뷰 정합성 통합 테스트"
                );

        assertThat(cancelledOrder.status())
                .isEqualTo("CANCELLED");

        // 취소된 주문의 리뷰만 공개 목록에서 제외
        assertThat(
                reviewService.getPublicReviews(bookId, PAGEABLE)
                        .getTotalElements()
        ).isEqualTo(1);

        assertThat(
                reviewService.getPublicReviews(bookId, PAGEABLE)
                        .getContent()
        ).extracting(PublicReviewResponse::reviewId)
                .containsExactly(activeReview.reviewId());

        // 취소된 주문의 리뷰는 공개 상세 조회 불가
        assertThatThrownBy(() ->
                reviewService.getPublicReview(
                        cancelledReview.reviewId()
                )
        ).isInstanceOfSatisfying(
                CustomException.class,
                exception -> assertThat(exception.getErrorCode())
                        .isEqualTo(ErrorCode.REVIEW_NOT_FOUND)
        );

        // 정상 주문의 리뷰는 공개 상세 조회 유지
        PublicReviewResponse activeDetail =
                reviewService.getPublicReview(
                        activeReview.reviewId()
                );

        assertThat(activeDetail.rating()).isEqualTo(3);
        assertThat(activeDetail.content())
                .isEqualTo("유지할 주문의 리뷰");

        // 취소된 리뷰는 평균 별점 및 리뷰 수에서 제외
        assertRatingSummary(1, 3.0);

        // 두 리뷰의 DB 원본은 모두 보존
        assertThat(countReviewsForOrderItem()).isEqualTo(1);

        assertThat(
                countReviewsForOrderItem(secondOrderItemId)
        ).isEqualTo(1);

        assertThat(
                reviewRepository.existsById(
                        cancelledReview.reviewId()
                )
        ).isTrue();

        assertThat(
                reviewRepository.existsById(
                        activeReview.reviewId()
                )
        ).isTrue();

        // 본인 리뷰 목록에서는 취소된 리뷰도 조회 가능
        assertThat(
                reviewService.getMyReviews(memberId, PAGEABLE)
                        .getTotalElements()
        ).isEqualTo(2);

        assertThat(
                reviewService.getMyReviews(memberId, PAGEABLE)
                        .getContent()
        ).extracting(MyReviewResponse::reviewId)
                .containsExactlyInAnyOrder(
                        cancelledReview.reviewId(),
                        activeReview.reviewId()
                );

        // 취소된 리뷰의 별점과 내용도 그대로 보존
        assertThat(
                reviewService.getMyReviews(memberId, PAGEABLE)
                        .getContent()
        ).anySatisfy(review -> {

            assertThat(review.reviewId())
                    .isEqualTo(cancelledReview.reviewId());

            assertThat(review.rating()).isEqualTo(5);

            assertThat(review.content())
                    .isEqualTo("취소할 주문의 리뷰");
        });
    }

    // =========================================================
    // IT-06. 취소된 주문의 신규 리뷰 작성 제한
    // =========================================================

    @Test
    @DisplayName("IT-06. 결제 후 취소된 주문의 신규 리뷰 작성 거부 및 미저장 확인")
    void rejectsReviewAfterCancellation() {

        payOrder();

        OrderResponse cancelled =
                orderPaymentService.cancelOrder(
                        memberId,
                        orderId,
                        "리뷰 작성 전 주문 취소"
                );

        assertThat(cancelled.status())
                .isEqualTo("CANCELLED");

        assertThatThrownBy(() ->
                createReview(5, "취소된 주문의 신규 리뷰")
        ).isInstanceOfSatisfying(
                CustomException.class,
                exception -> assertThat(exception.getErrorCode())
                        .isEqualTo(ErrorCode.PURCHASE_REQUIRED)
        );

        assertThat(countReviewsForOrderItem()).isZero();

        assertThat(
                reviewService.getPublicReviews(bookId, PAGEABLE)
                        .getTotalElements()
        ).isZero();

        assertThat(
                reviewService.getMyReviews(memberId, PAGEABLE)
                        .getTotalElements()
        ).isZero();

        assertRatingSummary(0, null);
    }
}
