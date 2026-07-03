package com.ecommerce.order.controller;

import com.ecommerce.catalog.dto.PagedResponse;
import com.ecommerce.order.dto.OrderResponse;
import com.ecommerce.order.dto.UpdateOrderStatusRequest;
import com.ecommerce.order.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Order endpoints for customers and admins.
 * Requirements 6.1–6.5, 7.1–7.3, 8.1–8.3.
 */
@RestController
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    // ── Customer endpoints ──────────────────────────────────────────────────

    @PostMapping("/api/orders")
    public ResponseEntity<OrderResponse> checkout(@AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.checkout(userId));
    }

    @GetMapping("/api/orders")
    public ResponseEntity<List<OrderResponse>> myOrders(@AuthenticationPrincipal UUID userId) {
        return ResponseEntity.ok(orderService.getOrdersForCustomer(userId));
    }

    @GetMapping("/api/orders/{id}")
    public ResponseEntity<OrderResponse> getOrder(@AuthenticationPrincipal UUID userId,
                                                   @PathVariable UUID id) {
        return ResponseEntity.ok(orderService.getOrder(id, userId));
    }

    // ── Admin endpoints ─────────────────────────────────────────────────────

    @GetMapping("/api/admin/orders")
    public ResponseEntity<PagedResponse<OrderResponse>> allOrders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int limit) {
        return ResponseEntity.ok(orderService.getAllOrders(page, limit));
    }

    @PatchMapping("/api/admin/orders/{id}")
    public ResponseEntity<OrderResponse> updateStatus(@PathVariable UUID id,
                                                       @Valid @RequestBody UpdateOrderStatusRequest request) {
        return ResponseEntity.ok(orderService.updateOrderStatus(id, request.getStatus()));
    }
}
