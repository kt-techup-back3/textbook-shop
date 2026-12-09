package com.stacktion.textbook.order.service;

import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.order.dto.OrderCreateRequest;
import com.stacktion.textbook.order.dto.OrderResponse;
import java.util.concurrent.atomic.AtomicInteger;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.ConcurrencyFailureException;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;

/**
 * 낙관적 락 재시도 담당
 * 저장할 때 "누가 먼저 재고를 바꿨네!"(버전 충돌)로 실패하면, 잠깐 쉬고 처음부터 다시 주문해요.
 *
 * ⚠️ 여기엔 @Transactional을 붙이지 않아요.
 *    다시 시도할 때마다 "새 트랜잭션"으로 해야 최신 재고를 다시 읽을 수 있어요.
 */
@Component
@RequiredArgsConstructor
public class OptimisticOrderFacade {

    private static final int MAX_RETRY = 300;

    private final OrderService orderService;

    /** 발표용: 지금까지 재시도한 횟수 */
    private final AtomicInteger retryCount = new AtomicInteger();

    public OrderResponse createOrder(Long memberId, OrderCreateRequest request) throws InterruptedException {
        for (int attempt = 1; attempt <= MAX_RETRY; attempt++) {
            try {
                return orderService.createOrderWithOptimisticLock(memberId, request);
            } catch (ConcurrencyFailureException e) {
                // 버전 충돌, 잠금 실패 등 "동시에 해서 생긴 에러"면 다시 시도
                retryCount.incrementAndGet();
                Thread.sleep(ThreadLocalRandom.current().nextInt(5, 30));   // 5~30ms 랜덤으로 쉬기
            }
            
        }
        throw new CustomException(ErrorCode.INTERNAL_SERVER_ERROR);   // 너무 많이 실패
    }

    public int getRetryCount() {
        return retryCount.get();
    }

    public void resetRetryCount() {
        retryCount.set(0);
    }
}