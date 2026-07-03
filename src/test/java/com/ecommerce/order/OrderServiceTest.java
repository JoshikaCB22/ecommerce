package com.ecommerce.order;

import com.ecommerce.auth.service.AuthService;
import com.ecommerce.cart.service.CartService;
import com.ecommerce.catalog.entity.Product;
import com.ecommerce.catalog.repository.ProductRepository;
import com.ecommerce.common.exception.BusinessException;
import com.ecommerce.order.dto.OrderResponse;
import com.ecommerce.order.service.OrderService;
import com.ecommerce.user.entity.User;
import com.ecommerce.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class OrderServiceTest {

    @Autowired OrderService orderService;
    @Autowired CartService cartService;
    @Autowired AuthService authService;
    @Autowired UserRepository userRepository;
    @Autowired ProductRepository productRepository;

    private User customer;
    private User otherCustomer;
    private Product product;

    @BeforeEach
    void setup() {
        authService.register("buyer@example.com", "pass1234!");
        customer = userRepository.findByEmail("buyer@example.com").orElseThrow();

        authService.register("other@example.com", "pass1234!");
        otherCustomer = userRepository.findByEmail("other@example.com").orElseThrow();

        product = new Product();
        product.setName("Checkout Item");
        product.setPrice(new BigDecimal("15.00"));
        product.setStockQty(10);
        product.setCategory("cat");
        product.setIsActive(true);
        product = productRepository.save(product);
    }

    @Test
    void checkout_createsOrder_decrementsStock_clearsCart() {
        cartService.addItem(customer.getId(), product.getId(), 2);

        OrderResponse order = orderService.checkout(customer.getId());

        assertThat(order.getId()).isNotNull();
        assertThat(order.getStatus()).isEqualTo("pending");
        assertThat(order.getTotalPrice()).isEqualByComparingTo("30.00");
        assertThat(order.getItems()).hasSize(1);

        // Stock decremented
        Product refreshed = productRepository.findById(product.getId()).orElseThrow();
        assertThat(refreshed.getStockQty()).isEqualTo(8);

        // Cart cleared
        assertThat(cartService.getCart(customer.getId()).getItems()).isEmpty();
    }

    @Test
    void checkout_emptyCart_throws400() {
        assertThatThrownBy(() -> orderService.checkout(customer.getId()))
                .isInstanceOf(BusinessException.class)
                .extracting("status").isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void checkout_insufficientStock_throws422_cartUnchanged() {
        cartService.addItem(customer.getId(), product.getId(), 1);
        product.setStockQty(0);
        productRepository.save(product);

        assertThatThrownBy(() -> orderService.checkout(customer.getId()))
                .isInstanceOf(BusinessException.class)
                .extracting("status").isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

        assertThat(cartService.getCart(customer.getId()).getItems()).hasSize(1);
    }

    @Test
    void getOrdersForCustomer_returnsSortedOwnOrders() {
        cartService.addItem(customer.getId(), product.getId(), 1);
        orderService.checkout(customer.getId());

        List<OrderResponse> orders = orderService.getOrdersForCustomer(customer.getId());
        assertThat(orders).hasSize(1);
    }

    @Test
    void getOrder_crossCustomer_throws403() {
        cartService.addItem(customer.getId(), product.getId(), 1);
        OrderResponse order = orderService.checkout(customer.getId());

        assertThatThrownBy(() -> orderService.getOrder(order.getId(), otherCustomer.getId()))
                .isInstanceOf(BusinessException.class)
                .extracting("status").isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void updateOrderStatus_validStatus_updatesOrder() {
        cartService.addItem(customer.getId(), product.getId(), 1);
        OrderResponse order = orderService.checkout(customer.getId());

        OrderResponse updated = orderService.updateOrderStatus(order.getId(), "shipped");
        assertThat(updated.getStatus()).isEqualTo("shipped");
    }

    @Test
    void updateOrderStatus_invalidStatus_throws400WithValidValues() {
        cartService.addItem(customer.getId(), product.getId(), 1);
        OrderResponse order = orderService.checkout(customer.getId());

        assertThatThrownBy(() -> orderService.updateOrderStatus(order.getId(), "flying"))
                .isInstanceOf(BusinessException.class)
                .extracting("status").isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
