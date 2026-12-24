package com.stacktion.textbook.order.controller;

import com.stacktion.textbook.global.response.ApiResponse;
import com.stacktion.textbook.order.dto.DeliveryStatusResponse;
import com.stacktion.textbook.order.service.OrderDeliveryService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 배송 상태 변경 API (관리자 전용, /api/admin/** 는 SecurityConfig 에서 ADMIN 만 허용)
 * Swagger 설명은 AdminOrderDeliveryApi 인터페이스에 있어요.
 */
@Tag(name = "Admin Delivery", description = "관리자 배송 상태 변경 API")
@RestController
@RequestMapping("/api/admin/orders")
@RequiredArgsConstructor
public class AdminOrderDeliveryController implements AdminOrderDeliveryApi {

    private final OrderDeliveryService orderDeliveryService;

    @Override
    @PostMapping("/{orderId}/delivery/start")
    public ResponseEntity<ApiResponse<DeliveryStatusResponse>> startShipping(@PathVariable("orderId") Long orderId) {
        return ResponseEntity.ok(ApiResponse.ok(orderDeliveryService.startShipping(orderId), "배송을 시작했습니다."));
    }

    @Override
    @PostMapping("/{orderId}/delivery/complete")
    public ResponseEntity<ApiResponse<DeliveryStatusResponse>> completeDelivery(@PathVariable("orderId") Long orderId) {
        return ResponseEntity.ok(ApiResponse.ok(orderDeliveryService.completeDelivery(orderId), "배송을 완료했습니다."));
    }
}
