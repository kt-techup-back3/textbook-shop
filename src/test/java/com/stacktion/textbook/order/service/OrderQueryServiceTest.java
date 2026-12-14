package com.stacktion.textbook.order.service;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.order.dto.OrderDetailResponse;
import com.stacktion.textbook.order.dto.OrderPageResponse;
import com.stacktion.textbook.order.entity.Order;
import com.stacktion.textbook.order.repository.OrderRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderQueryServiceTest {

    private static final Long MEMBER_ID = 1L;
    private static final Long OTHER_MEMBER_ID = 2L;
    private static final Long ORDER_ID = 10L;
    private static final Long BOOK_ID = 21L;
    private static final Long ORDER_ITEM_ID = 31L;

    private static final LocalDateTime CREATED_AT =
            LocalDateTime.of(2026, 12, 10, 10, 30);

    @Mock
    private OrderRepository orderRepository;

    @InjectMocks
    private OrderQueryService orderQueryService;

    private Order order;

    @BeforeEach
    void setUp() {
        Member member = Member.builder()
                .email("order@test.com")
                .password("test-password")
                .name("테스트 회원")
                .role("USER")
                .build();

        ReflectionTestUtils.setField(
                member, "id", MEMBER_ID
        );

        Book book = new Book(
                "Spring Boot 실전 입문",
                "테스트 저자",
                "테스트 출판사",
                null,
                "BACKEND",
                "테스트 교재",
                32000,
                10,
                null,
                Book.Status.ON_SALE
        );

        ReflectionTestUtils.setField(
                book, "id", BOOK_ID
        );

        order = Order.create(member);

        ReflectionTestUtils.setField(
                order, "id", ORDER_ID
        );

        ReflectionTestUtils.setField(
                order, "createdAt", CREATED_AT
        );

        order.addItem(book, 2);

        ReflectionTestUtils.setField(
                order.getOrderItems().get(0), "id", ORDER_ITEM_ID
        );
    }

    // ==================================================
    // 주문 목록 조회
    // ==================================================

    // 01. 정상 주문 목록 조회
    @Test
    @DisplayName("본인 주문 목록을 정상적으로 조회한다")
    void getsOrdersSuccessfully() {
        when(orderRepository.findAllByMember_Id(
                eq(MEMBER_ID),
                any(Pageable.class)
        )).thenAnswer(invocation -> {
            Pageable pageable = invocation.getArgument(1);

            return new PageImpl<>(
                    List.of(order),
                    pageable,
                    1
            );
        });

        OrderPageResponse response =
                orderQueryService.getOrders(
                        MEMBER_ID, 0, 10
                );

        assertThat(response.content()).hasSize(1);
        assertThat(response.page()).isZero();
        assertThat(response.size()).isEqualTo(10);
        assertThat(response.totalElements()).isEqualTo(1L);
        assertThat(response.totalPages()).isEqualTo(1);

        var summary = response.content().get(0);

        assertThat(summary.orderId()).isEqualTo(ORDER_ID);
        assertThat(summary.status())
                .isEqualTo("PENDING_PAYMENT");
        assertThat(summary.totalPrice()).isEqualTo(64000);
        assertThat(summary.createdAt()).isEqualTo(CREATED_AT);

        verify(orderRepository).findAllByMember_Id(
                eq(MEMBER_ID),
                any(Pageable.class)
        );
    }

    // 02. 빈 주문 목록
    @Test
    @DisplayName("주문 내역이 없으면 빈 목록을 반환한다")
    void returnsEmptyOrderList() {
        when(orderRepository.findAllByMember_Id(
                eq(MEMBER_ID),
                any(Pageable.class)
        )).thenAnswer(invocation -> {
            Pageable pageable = invocation.getArgument(1);

            return Page.<Order>empty(pageable);
        });

        OrderPageResponse response =
                orderQueryService.getOrders(
                        MEMBER_ID, 0, 10
                );

        assertThat(response.content()).isEmpty();
        assertThat(response.page()).isZero();
        assertThat(response.size()).isEqualTo(10);
        assertThat(response.totalElements()).isZero();
        assertThat(response.totalPages()).isZero();
    }

    // 03. 조회 범위를 벗어난 페이지
    @Test
    @DisplayName("범위 밖 페이지는 빈 목록과 전체 건수를 반환한다")
    void returnsOutOfRangePage() {
        when(orderRepository.findAllByMember_Id(
                eq(MEMBER_ID),
                any(Pageable.class)
        )).thenAnswer(invocation -> {
            Pageable pageable = invocation.getArgument(1);

            return new PageImpl<Order>(
                    List.of(),
                    pageable,
                    21
            );
        });

        OrderPageResponse response =
                orderQueryService.getOrders(
                        MEMBER_ID, 5, 10
                );

        assertThat(response.content()).isEmpty();
        assertThat(response.page()).isEqualTo(5);
        assertThat(response.size()).isEqualTo(10);
        assertThat(response.totalElements()).isEqualTo(21L);
        assertThat(response.totalPages()).isEqualTo(3);
    }

    // 04. Pageable 및 정렬 전달
    @Test
    @DisplayName("페이지 정보와 최신 주문순 정렬을 Repository에 전달한다")
    void passesCorrectPageableAndSort() {
        when(orderRepository.findAllByMember_Id(
                eq(MEMBER_ID),
                any(Pageable.class)
        )).thenAnswer(invocation -> {
            Pageable pageable = invocation.getArgument(1);

            return Page.<Order>empty(pageable);
        });

        orderQueryService.getOrders(
                MEMBER_ID, 2, 20
        );

        ArgumentCaptor<Pageable> captor =
                ArgumentCaptor.forClass(Pageable.class);

        verify(orderRepository).findAllByMember_Id(
                eq(MEMBER_ID),
                captor.capture()
        );

        Pageable pageable = captor.getValue();

        assertThat(pageable.getPageNumber()).isEqualTo(2);
        assertThat(pageable.getPageSize()).isEqualTo(20);
        assertThat(pageable.getOffset()).isEqualTo(40L);

        assertThat(pageable.getSort().stream().toList())
                .containsExactly(
                        Sort.Order.desc("createdAt"),
                        Sort.Order.desc("id")
                );
    }

    // 05. 인증 정보 없음
    @Test
    @DisplayName("회원 ID가 없으면 주문 목록 조회를 거부한다")
    void rejectsUnauthenticatedOrderList() {
        assertThatThrownBy(() ->
                orderQueryService.getOrders(
                        null, 0, 10
                )
        )
                .isInstanceOf(CustomException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);

        verifyNoInteractions(orderRepository);
    }

    // 06~08. 잘못된 페이징 값
    @ParameterizedTest
    @CsvSource({
            "-1, 10",
            "0, 0",
            "0, 101"
    })
    @DisplayName("잘못된 페이징 값을 DB 조회 전에 거부한다")
    void rejectsInvalidPagination(
            int page,
            int size
    ) {
        assertThatThrownBy(() ->
                orderQueryService.getOrders(
                        MEMBER_ID, page, size
                )
        )
                .isInstanceOf(CustomException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_INPUT);

        verifyNoInteractions(orderRepository);
    }

    // 09~10. 허용되는 페이지 크기 경계
    @ParameterizedTest
    @ValueSource(ints = {1, 100})
    @DisplayName("페이지 크기 최솟값과 최댓값을 허용한다")
    void acceptsPageSizeBoundaries(int size) {
        when(orderRepository.findAllByMember_Id(
                eq(MEMBER_ID),
                any(Pageable.class)
        )).thenAnswer(invocation -> {
            Pageable pageable = invocation.getArgument(1);

            return Page.<Order>empty(pageable);
        });

        OrderPageResponse response =
                orderQueryService.getOrders(
                        MEMBER_ID, 0, size
                );

        assertThat(response.size()).isEqualTo(size);

        ArgumentCaptor<Pageable> captor =
                ArgumentCaptor.forClass(Pageable.class);

        verify(orderRepository).findAllByMember_Id(
                eq(MEMBER_ID),
                captor.capture()
        );

        assertThat(captor.getValue().getPageSize())
                .isEqualTo(size);
    }

    // 11~12. 허용되는 오프셋 경계
    @ParameterizedTest
    @CsvSource({
            "21474836, 100, 2147483600",
            "2147483647, 1, 2147483647"
    })
    @DisplayName("정수 범위 이내의 페이지 오프셋을 허용한다")
    void acceptsValidOffsetBoundary(
            int page,
            int size,
            long expectedOffset
    ) {
        when(orderRepository.findAllByMember_Id(
                eq(MEMBER_ID),
                any(Pageable.class)
        )).thenAnswer(invocation -> {
            Pageable pageable = invocation.getArgument(1);

            return Page.<Order>empty(pageable);
        });

        OrderPageResponse response =
                orderQueryService.getOrders(
                        MEMBER_ID, page, size
                );

        assertThat(response.page()).isEqualTo(page);
        assertThat(response.size()).isEqualTo(size);
        assertThat(response.content()).isEmpty();

        ArgumentCaptor<Pageable> captor =
                ArgumentCaptor.forClass(Pageable.class);

        verify(orderRepository).findAllByMember_Id(
                eq(MEMBER_ID),
                captor.capture()
        );

        assertThat(captor.getValue().getOffset())
                .isEqualTo(expectedOffset);
    }

    // 13~14. 허용 범위를 초과한 오프셋
    @ParameterizedTest
    @CsvSource({
            "21474837, 100",
            "2147483647, 100"
    })
    @DisplayName("정수 범위를 초과한 페이지 오프셋을 거부한다")
    void rejectsOffsetOverflow(
            int page,
            int size
    ) {
        assertThatThrownBy(() ->
                orderQueryService.getOrders(
                        MEMBER_ID, page, size
                )
        )
                .isInstanceOf(CustomException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_INPUT);

        verifyNoInteractions(orderRepository);
    }

    // ==================================================
    // 주문 상세 조회
    // ==================================================

    // 15. 정상 주문 상세 조회
    @Test
    @DisplayName("본인 주문의 상세 정보를 정상적으로 조회한다")
    void getsOrderDetailSuccessfully() {
        order.markPaid();

        when(orderRepository.findDetailById(ORDER_ID))
                .thenReturn(Optional.of(order));

        OrderDetailResponse response =
                orderQueryService.getOrder(
                        MEMBER_ID, ORDER_ID
                );

        assertThat(response.orderId()).isEqualTo(ORDER_ID);
        assertThat(response.status()).isEqualTo("PAID");
        assertThat(response.totalPrice()).isEqualTo(64000);
        assertThat(response.createdAt()).isEqualTo(CREATED_AT);
        assertThat(response.items()).hasSize(1);

        OrderDetailResponse.Item item =
                response.items().get(0);

        assertThat(item.orderItemId()).isEqualTo(ORDER_ITEM_ID);
        assertThat(item.bookId()).isEqualTo(BOOK_ID);
        assertThat(item.title())
                .isEqualTo("Spring Boot 실전 입문");
        assertThat(item.quantity()).isEqualTo(2);
        assertThat(item.orderPrice()).isEqualTo(32000);

        verify(orderRepository).findDetailById(ORDER_ID);
    }

    // 16. 인증 정보 없음
    @Test
    @DisplayName("회원 ID가 없으면 주문 상세 조회를 거부한다")
    void rejectsUnauthenticatedOrderDetail() {
        assertThatThrownBy(() ->
                orderQueryService.getOrder(
                        null, ORDER_ID
                )
        )
                .isInstanceOf(CustomException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);

        verifyNoInteractions(orderRepository);
    }

    // 17~19. 잘못된 주문 ID
    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, -1L})
    @DisplayName("잘못된 주문 ID를 DB 조회 전에 거부한다")
    void rejectsInvalidOrderId(Long orderId) {
        assertThatThrownBy(() ->
                orderQueryService.getOrder(
                        MEMBER_ID, orderId
                )
        )
                .isInstanceOf(CustomException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_INPUT);

        verifyNoInteractions(orderRepository);
    }

    // 20. 존재하지 않는 주문
    @Test
    @DisplayName("존재하지 않는 주문은 ORDER_NOT_FOUND를 반환한다")
    void rejectsMissingOrder() {
        when(orderRepository.findDetailById(ORDER_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                orderQueryService.getOrder(
                        MEMBER_ID, ORDER_ID
                )
        )
                .isInstanceOf(CustomException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ORDER_NOT_FOUND);

        verify(orderRepository).findDetailById(ORDER_ID);
    }

    // 21. 다른 회원의 주문
    @Test
    @DisplayName("다른 회원의 주문은 FORBIDDEN을 반환한다")
    void rejectsOtherMembersOrder() {
        when(orderRepository.findDetailById(ORDER_ID))
                .thenReturn(Optional.of(order));

        assertThatThrownBy(() ->
                orderQueryService.getOrder(
                        OTHER_MEMBER_ID, ORDER_ID
                )
        )
                .isInstanceOf(CustomException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        verify(orderRepository).findDetailById(ORDER_ID);
    }
}
