package com.ecommerce.order.dto;

import com.ecommerce.order.entity.Order;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Data
public class OrderResponse {
    private UUID id;
    private String status;
    private BigDecimal totalPrice;
    private List<OrderItemResponse> items;
    private LocalDateTime createdAt;

    public static OrderResponse from(Order order) {
        OrderResponse r = new OrderResponse();
        r.id = order.getId();
        r.status = order.getStatus().name().toLowerCase();
        r.totalPrice = order.getTotalPrice();
        r.items = order.getItems().stream().map(OrderItemResponse::from).collect(Collectors.toList());
        r.createdAt = order.getCreatedAt();
        return r;
    }
}
