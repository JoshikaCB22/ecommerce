package com.ecommerce.cart;

import com.ecommerce.auth.service.AuthService;
import com.ecommerce.cart.dto.CartResponse;
import com.ecommerce.cart.service.CartService;
import com.ecommerce.catalog.entity.Product;
import com.ecommerce.catalog.repository.ProductRepository;
import com.ecommerce.common.exception.BusinessException;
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

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CartServiceTest {

    @Autowired CartService cartService;
    @Autowired AuthService authService;
    @Autowired UserRepository userRepository;
    @Autowired ProductRepository productRepository;

    private User user;
    private Product product;

    @BeforeEach
    void setup() {
        authService.register("shopper@example.com", "pass1234!");
        user = userRepository.findByEmail("shopper@example.com").orElseThrow();

        product = new Product();
        product.setName("Test Item");
        product.setDescription("desc");
        product.setPrice(new BigDecimal("10.00"));
        product.setStockQty(20);
        product.setCategory("test");
        product.setIsActive(true);
        product = productRepository.save(product);
    }

    @Test
    void addItem_newItem_appearsInCart() {
        CartResponse cart = cartService.addItem(user.getId(), product.getId(), 2);
        assertThat(cart.getItems()).hasSize(1);
        assertThat(cart.getItems().get(0).getQuantity()).isEqualTo(2);
    }

    @Test
    void addItem_existingItem_accumulatesQuantity() {
        cartService.addItem(user.getId(), product.getId(), 2);
        CartResponse cart = cartService.addItem(user.getId(), product.getId(), 3);
        assertThat(cart.getItems().get(0).getQuantity()).isEqualTo(5);
    }

    @Test
    void addItem_outOfStock_throws422() {
        product.setStockQty(0);
        productRepository.save(product);

        assertThatThrownBy(() -> cartService.addItem(user.getId(), product.getId(), 1))
                .isInstanceOf(BusinessException.class)
                .extracting("status").isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    void getCart_includesAllDisplayFields() {
        cartService.addItem(user.getId(), product.getId(), 3);
        CartResponse cart = cartService.getCart(user.getId());

        CartResponse.CartItemResponse item = cart.getItems().get(0);
        assertThat(item.getProductName()).isEqualTo("Test Item");
        assertThat(item.getUnitPrice()).isEqualByComparingTo("10.00");
        assertThat(item.getQuantity()).isEqualTo(3);
        assertThat(item.getLineTotal()).isEqualByComparingTo("30.00");
    }

    @Test
    void updateItem_toZero_removesItem() {
        cartService.addItem(user.getId(), product.getId(), 2);
        CartResponse cart = cartService.updateItem(user.getId(), product.getId(), 0);
        assertThat(cart.getItems()).isEmpty();
    }

    @Test
    void removeItem_removesFromCart() {
        cartService.addItem(user.getId(), product.getId(), 1);
        CartResponse cart = cartService.removeItem(user.getId(), product.getId());
        assertThat(cart.getItems()).isEmpty();
    }

    @Test
    void clearCart_emptiesCart() {
        cartService.addItem(user.getId(), product.getId(), 1);
        cartService.clearCart(user.getId());
        assertThat(cartService.getCart(user.getId()).getItems()).isEmpty();
    }
}
