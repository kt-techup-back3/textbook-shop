package com.stacktion.textbook.order.service;

import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.order.dto.OrderDetailResponse;
import com.stacktion.textbook.order.dto.OrderPageResponse;
import com.stacktion.textbook.order.entity.Order;
import com.stacktion.textbook.order.repository.OrderRepository;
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
public class OrderQueryService {

    private final OrderRepository orderRepository;

    /** 본인 주문 목록 조회 */
    public OrderPageResponse getOrders(
            Long memberId, int page, int size
    ) {
        validateMemberId(memberId);

        if (page < 0 || size < 1 || size > 100) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        // JPA 조회 가능 오프셋 범위 검증
        if ((long) page * size > Integer.MAX_VALUE) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        // 최신 주문순, 동일 주문일시는 주문 ID 내림차순
        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(
                        Sort.Order.desc("createdAt"),
                        Sort.Order.desc("id")
                )
        );

        Page<Order> orders =
                orderRepository.findAllByMember_Id(memberId, pageable);

        return OrderPageResponse.from(orders);
    }

    /** 본인 주문 상세 조회 */
    public OrderDetailResponse getOrder(
            Long memberId, Long orderId
    ) {
        validateMemberId(memberId);

        if (orderId == null || orderId <= 0) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        Order order = orderRepository.findDetailById(orderId)
                .orElseThrow(() ->
                        new CustomException(ErrorCode.ORDER_NOT_FOUND));

        // 주문자 본인 여부 확인
        if (!order.getMember().getId().equals(memberId)) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }

        // 트랜잭션 내부에서 연관 엔티티를 DTO로 변환
        return OrderDetailResponse.from(order);
    }

    /** 인증된 회원 식별자 확인 */
    private void validateMemberId(Long memberId) {
        if (memberId == null) {
            throw new CustomException(ErrorCode.UNAUTHORIZED);
        }
    }
}