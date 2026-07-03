package com.ecommerce.catalog.dto;

import com.ecommerce.catalog.entity.Product;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
public class ProductResponse {
    private UUID id;
    private String name;
    private String description;
    private BigDecimal price;
    private Integer stockQty;
    private String category;
    private LocalDateTime createdAt;

    public static ProductResponse from(Product p) {
        ProductResponse r = new ProductResponse();
        r.id = p.getId();
        r.name = p.getName();
        r.description = p.getDescription();
        r.price = p.getPrice();
        r.stockQty = p.getStockQty();
        r.category = p.getCategory();
        r.createdAt = p.getCreatedAt();
        return r;
    }
}
