package com.ecommerce.integration;

import com.ecommerce.auth.service.AuthService;
import com.ecommerce.cart.service.CartService;
import com.ecommerce.catalog.entity.Product;
import com.ecommerce.catalog.repository.ProductRepository;
import com.ecommerce.order.dto.OrderResponse;
import com.ecommerce.order.service.OrderService;
import com.ecommerce.user.entity.User;
import com.ecommerce.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Full purchase lifecycle: register → login → browse → add to cart → checkout → view order.
 * Task 11.2 integration test.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PurchaseLifecycleTest {

    @Autowired AuthService authService;
    @Autowired CartService cartService;
    @Autowired OrderService orderService;
    @Autowired UserRepository userRepository;
    @Autowired ProductRepository productRepository;

    @Test
    void fullPurchaseLifecycle() {
        // 1. Register
        authService.register("lifecycle@example.com", "pass1234!");
        User user = userRepository.findByEmail("lifecycle@example.com").orElseThrow();
        assertThat(user.getRole()).isEqualTo(User.Role.USER);

        // 2. Browse — seed a product
        Product p1 = new Product();
        p1.setName("Lifecycle Product");
        p1.setPrice(new BigDecimal("25.00"));
        p1.setStockQty(5);
        p1.setCategory("test");
        p1.setIsActive(true);
        p1 = productRepository.save(p1);

        // 3. Add to cart
        cartService.addItem(user.getId(), p1.getId(), 2);
        assertThat(cartService.getCart(user.getId()).getItems()).hasSize(1);

        // 4. Checkout
        OrderResponse order = orderService.checkout(user.getId());
        assertThat(order.getStatus()).isEqualTo("pending");
        assertThat(order.getTotalPrice()).isEqualByComparingTo("50.00");

        // 5. Cart cleared
        assertThat(cartService.getCart(user.getId()).getItems()).isEmpty();

        // 6. View order
        OrderResponse fetched = orderService.getOrder(order.getId(), user.getId());
        assertThat(fetched.getId()).isEqualTo(order.getId());
        assertThat(fetched.getItems()).hasSize(1);
        assertThat(fetched.getItems().get(0).getProductName()).isEqualTo("Lifecycle Product");

        // 7. Order history
        List<OrderResponse> history = orderService.getOrdersForCustomer(user.getId());
        assertThat(history).hasSize(1);

        // 8. Stock decremented
        Product refreshed = productRepository.findById(p1.getId()).orElseThrow();
        assertThat(refreshed.getStockQty()).isEqualTo(3);
    }
}
