package com.ecommerce.catalog.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.math.BigDecimal;

/**
 * All fields optional for partial PATCH update.
 * Requirement 4.2: Only provided fields are updated.
 */
@Data
public class ProductUpdateRequest {
    private String name;
    private String description;

    @DecimalMin(value = "0.0", inclusive = true, message = "Price must be a non-negative number")
    private BigDecimal price;

    @Min(value = 0, message = "Stock quantity must be a non-negative number")
    private Integer stockQty;

    private String category;
}
