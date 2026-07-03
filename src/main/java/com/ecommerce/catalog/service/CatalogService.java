package com.ecommerce.catalog.service;

import com.ecommerce.catalog.dto.PagedResponse;
import com.ecommerce.catalog.dto.ProductRequest;
import com.ecommerce.catalog.dto.ProductResponse;
import com.ecommerce.catalog.dto.ProductUpdateRequest;
import com.ecommerce.catalog.entity.Product;
import com.ecommerce.catalog.repository.ProductRepository;
import com.ecommerce.common.exception.BusinessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Product catalog business logic.
 * Requirements 3.1–3.5, 4.1–4.5.
 */
@Service
public class CatalogService {

    private final ProductRepository productRepository;

    public CatalogService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public PagedResponse<ProductResponse> listProducts(String search, String category, int page, int limit) {
        PageRequest pageable = PageRequest.of(page, limit);
        Page<Product> result = productRepository.findActive(
                (search != null && !search.isBlank()) ? search : null,
                (category != null && !category.isBlank()) ? category : null,
                pageable);
        List<ProductResponse> items = result.getContent().stream()
                .map(ProductResponse::from)
                .collect(Collectors.toList());
        return new PagedResponse<>(items, result.getTotalElements(), page, limit);
    }

    @Transactional(readOnly = true)
    public ProductResponse getProduct(UUID id) {
        Product product = productRepository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND",
                        "Product with id '" + id + "' was not found."));
        return ProductResponse.from(product);
    }

    @Transactional
    public ProductResponse createProduct(ProductRequest request) {
        Product product = new Product();
        product.setName(request.getName());
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());
        product.setStockQty(request.getStockQty());
        product.setCategory(request.getCategory());
        product.setIsActive(true);
        product = productRepository.save(product);
        return ProductResponse.from(product);
    }

    @Transactional
    public ProductResponse updateProduct(UUID id, ProductUpdateRequest request) {
        Product product = productRepository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND",
                        "Product with id '" + id + "' was not found."));
        if (request.getName() != null) product.setName(request.getName());
        if (request.getDescription() != null) product.setDescription(request.getDescription());
        if (request.getPrice() != null) product.setPrice(request.getPrice());
        if (request.getStockQty() != null) product.setStockQty(request.getStockQty());
        if (request.getCategory() != null) product.setCategory(request.getCategory());
        product = productRepository.save(product);
        return ProductResponse.from(product);
    }

    @Transactional
    public void deleteProduct(UUID id) {
        Product product = productRepository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND",
                        "Product with id '" + id + "' was not found."));
        product.setIsActive(false);
        productRepository.save(product);
    }
}
