package com.stacktion.textbook.order.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.stacktion.textbook.global.response.ApiResponse;
import com.stacktion.textbook.order.dto.OrderDetailResponse;
import com.stacktion.textbook.order.dto.OrderPageResponse;
import com.stacktion.textbook.order.service.OrderQueryService;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@Tag(name = "Order Query", description = "회원 주문 조회 API")
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderQueryController implements OrderQueryApi {

    private final OrderQueryService orderQueryService;

    @Override
    @GetMapping
    public ApiResponse<OrderPageResponse> getOrders(
            @AuthenticationPrincipal Long memberId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size
    ) {
        return ApiResponse.ok(
                orderQueryService.getOrders(memberId, page, size)
        );
    }

    @Override
    @GetMapping("/{orderId}")
    public ApiResponse<OrderDetailResponse> getOrder(
            @AuthenticationPrincipal Long memberId,
            @PathVariable("orderId") Long orderId
    ) {
        return ApiResponse.ok(
                orderQueryService.getOrder(memberId, orderId)
        );
    }
}
