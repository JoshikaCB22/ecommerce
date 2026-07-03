package com.ecommerce.cart.service;

import com.ecommerce.cart.dto.CartResponse;
import com.ecommerce.cart.dto.CartResponse.CartItemResponse;
import com.ecommerce.cart.entity.CartItem;
import com.ecommerce.cart.repository.CartItemRepository;
import com.ecommerce.catalog.entity.Product;
import com.ecommerce.catalog.repository.ProductRepository;
import com.ecommerce.common.exception.BusinessException;
import com.ecommerce.user.entity.User;
import com.ecommerce.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Cart business logic.
 * Requirements 5.1–5.5.
 */
@Service
public class CartService {

    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    public CartService(CartItemRepository cartItemRepository,
                       ProductRepository productRepository,
                       UserRepository userRepository) {
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public CartResponse getCart(UUID userId) {
        List<CartItem> items = cartItemRepository.findByUserId(userId);
        return toCartResponse(items);
    }

    @Transactional
    public CartResponse addItem(UUID userId, UUID productId, int quantity) {
        Product product = productRepository.findByIdAndIsActiveTrue(productId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND",
                        "Product with id '" + productId + "' was not found."));

        if (product.getStockQty() == 0) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "OUT_OF_STOCK",
                    "Product '" + product.getName() + "' is out of stock.");
        }

        Optional<CartItem> existing = cartItemRepository.findByUserIdAndProductId(userId, productId);
        if (existing.isPresent()) {
            CartItem item = existing.get();
            item.setQuantity(item.getQuantity() + quantity);
            cartItemRepository.save(item);
        } else {
            User user = userRepository.getReferenceById(userId);
            CartItem item = new CartItem();
            item.setUser(user);
            item.setProduct(product);
            item.setQuantity(quantity);
            cartItemRepository.save(item);
        }

        return getCart(userId);
    }

    @Transactional
    public CartResponse updateItem(UUID userId, UUID productId, int quantity) {
        CartItem item = cartItemRepository.findByUserIdAndProductId(userId, productId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "CART_ITEM_NOT_FOUND",
                        "Cart item for product '" + productId + "' was not found."));

        if (quantity == 0) {
            cartItemRepository.delete(item);
        } else {
            item.setQuantity(quantity);
            cartItemRepository.save(item);
        }
        return getCart(userId);
    }

    @Transactional
    public CartResponse removeItem(UUID userId, UUID productId) {
        CartItem item = cartItemRepository.findByUserIdAndProductId(userId, productId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "CART_ITEM_NOT_FOUND",
                        "Cart item for product '" + productId + "' was not found."));
        cartItemRepository.delete(item);
        return getCart(userId);
    }

    @Transactional
    public void clearCart(UUID userId) {
        cartItemRepository.deleteByUserId(userId);
    }

    private CartResponse toCartResponse(List<CartItem> items) {
        List<CartItemResponse> responseItems = items.stream().map(item -> {
            BigDecimal unitPrice = item.getProduct().getPrice();
            BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(item.getQuantity()));
            return new CartItemResponse(
                    item.getProduct().getId().toString(),
                    item.getProduct().getName(),
                    unitPrice,
                    item.getQuantity(),
                    lineTotal
            );
        }).collect(Collectors.toList());
        return new CartResponse(responseItems);
    }
}
