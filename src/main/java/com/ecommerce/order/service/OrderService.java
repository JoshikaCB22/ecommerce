package com.ecommerce.order.service;

import com.ecommerce.cart.entity.CartItem;
import com.ecommerce.cart.repository.CartItemRepository;
import com.ecommerce.cart.service.CartService;
import com.ecommerce.catalog.entity.Product;
import com.ecommerce.catalog.repository.ProductRepository;
import com.ecommerce.common.exception.BusinessException;
import com.ecommerce.order.dto.OrderResponse;
import com.ecommerce.order.entity.Order;
import com.ecommerce.order.entity.Order.OrderStatus;
import com.ecommerce.order.entity.OrderItem;
import com.ecommerce.order.repository.OrderRepository;
import com.ecommerce.user.entity.User;
import com.ecommerce.user.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Order business logic — checkout, tracking, admin management.
 * Requirements 6.1–6.5, 7.1–7.3, 8.1–8.3, 9.4.
 */
@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final CartService cartService;

    public OrderService(OrderRepository orderRepository,
                        CartItemRepository cartItemRepository,
                        ProductRepository productRepository,
                        UserRepository userRepository,
                        CartService cartService) {
        this.orderRepository = orderRepository;
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.cartService = cartService;
    }

    /**
     * Checkout: validate cart → check stock → create order (transactional).
     * Requirements 6.1–6.5, 9.4.
     */
    @Transactional
    public OrderResponse checkout(UUID userId) {
        List<CartItem> cartItems = cartItemRepository.findByUserId(userId);

        if (cartItems.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "EMPTY_CART",
                    "Cannot checkout with an empty cart.");
        }

        // Validate stock for all items before writing anything
        for (CartItem item : cartItems) {
            Product product = productRepository.findById(item.getProduct().getId())
                    .orElseThrow(() -> new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY,
                            "PRODUCT_UNAVAILABLE", "A product in your cart is no longer available."));
            if (product.getStockQty() < item.getQuantity()) {
                throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "INSUFFICIENT_STOCK",
                        "Insufficient stock for product '" + product.getName() + "'.");
            }
        }

        // Create order and order items, decrement stock
        User user = userRepository.getReferenceById(userId);
        Order order = new Order();
        order.setUser(user);
        order.setStatus(OrderStatus.PENDING);

        BigDecimal total = BigDecimal.ZERO;
        for (CartItem cartItem : cartItems) {
            Product product = productRepository.findById(cartItem.getProduct().getId()).orElseThrow();

            OrderItem orderItem = new OrderItem();
            orderItem.setOrder(order);
            orderItem.setProduct(product);
            orderItem.setProductName(product.getName());
            orderItem.setUnitPrice(product.getPrice());
            orderItem.setQuantity(cartItem.getQuantity());
            order.getItems().add(orderItem);

            total = total.add(product.getPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity())));

            // Decrement stock
            product.setStockQty(product.getStockQty() - cartItem.getQuantity());
            productRepository.save(product);
        }

        order.setTotalPrice(total);
        order = orderRepository.save(order);

        // Clear cart after successful order creation
        cartService.clearCart(userId);

        return OrderResponse.from(order);
    }

    /**
     * Customer: list their own orders sorted newest first.
     * Requirement 7.1.
     */
    @Transactional(readOnly = true)
    public List<OrderResponse> getOrdersForCustomer(UUID userId) {
        return orderRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(OrderResponse::from)
                .collect(Collectors.toList());
    }

    /**
     * Customer: get single order — checks existence then ownership.
     * Requirements 7.2, 7.3.
     */
    @Transactional(readOnly = true)
    public OrderResponse getOrder(UUID orderId, UUID requestingUserId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND",
                        "Order with id '" + orderId + "' was not found."));

        if (!order.getUser().getId().equals(requestingUserId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                    "You do not have permission to view this order.");
        }

        return OrderResponse.from(order);
    }

    /**
     * Admin: paginated list of all orders.
     * Requirement 8.1.
     */
    @Transactional(readOnly = true)
    public com.ecommerce.catalog.dto.PagedResponse<OrderResponse> getAllOrders(int page, int limit) {
        Page<Order> result = orderRepository.findAll(PageRequest.of(page, limit));
        List<OrderResponse> items = result.getContent().stream()
                .map(OrderResponse::from)
                .collect(Collectors.toList());
        return new com.ecommerce.catalog.dto.PagedResponse<>(items, result.getTotalElements(), page, limit);
    }

    /**
     * Admin: update order status.
     * Requirements 8.2, 8.3.
     */
    @Transactional
    public OrderResponse updateOrderStatus(UUID orderId, String statusStr) {
        OrderStatus newStatus;
        try {
            newStatus = OrderStatus.valueOf(statusStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            String validValues = Arrays.stream(OrderStatus.values())
                    .map(s -> s.name().toLowerCase())
                    .collect(Collectors.joining(", "));
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_ORDER_STATUS",
                    "Invalid status '" + statusStr + "'. Valid values are: " + validValues + ".");
        }

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND",
                        "Order with id '" + orderId + "' was not found."));

        order.setStatus(newStatus);
        order = orderRepository.save(order);
        return OrderResponse.from(order);
    }
}
