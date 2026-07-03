package com.ecommerce.order.dto;

import com.ecommerce.order.entity.OrderItem;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class OrderItemResponse {
    private UUID id;
    private String productName;
    private BigDecimal unitPrice;
    private Integer quantity;
    private BigDecimal lineTotal;

    public static OrderItemResponse from(OrderItem item) {
        OrderItemResponse r = new OrderItemResponse();
        r.id = item.getId();
        r.productName = item.getProductName();
        r.unitPrice = item.getUnitPrice();
        r.quantity = item.getQuantity();
        r.lineTotal = item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
        return r;
    }
}
