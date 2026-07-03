package com.ecommerce.catalog;

import com.ecommerce.catalog.dto.PagedResponse;
import com.ecommerce.catalog.dto.ProductRequest;
import com.ecommerce.catalog.dto.ProductResponse;
import com.ecommerce.catalog.dto.ProductUpdateRequest;
import com.ecommerce.catalog.entity.Product;
import com.ecommerce.catalog.repository.ProductRepository;
import com.ecommerce.catalog.service.CatalogService;
import com.ecommerce.common.exception.BusinessException;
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
class CatalogServiceTest {

    @Autowired CatalogService catalogService;
    @Autowired ProductRepository productRepository;

    private Product activeProduct;
    private Product inactiveProduct;

    @BeforeEach
    void setup() {
        activeProduct = new Product();
        activeProduct.setName("Active Widget");
        activeProduct.setDescription("A great widget");
        activeProduct.setPrice(new BigDecimal("29.99"));
        activeProduct.setStockQty(10);
        activeProduct.setCategory("widgets");
        activeProduct.setIsActive(true);
        activeProduct = productRepository.save(activeProduct);

        inactiveProduct = new Product();
        inactiveProduct.setName("Deleted Gadget");
        inactiveProduct.setDescription("Old gadget");
        inactiveProduct.setPrice(new BigDecimal("9.99"));
        inactiveProduct.setStockQty(5);
        inactiveProduct.setCategory("gadgets");
        inactiveProduct.setIsActive(false);
        inactiveProduct = productRepository.save(inactiveProduct);
    }

    @Test
    void listProducts_returnsOnlyActiveProducts() {
        PagedResponse<ProductResponse> response = catalogService.listProducts(null, null, 0, 20);
        assertThat(response.getItems()).extracting("name").contains("Active Widget");
        assertThat(response.getItems()).extracting("name").doesNotContain("Deleted Gadget");
    }

    @Test
    void listProducts_searchByName_caseInsensitive() {
        PagedResponse<ProductResponse> result = catalogService.listProducts("active", null, 0, 20);
        assertThat(result.getItems()).extracting("name").contains("Active Widget");
    }

    @Test
    void listProducts_searchByDescription() {
        PagedResponse<ProductResponse> result = catalogService.listProducts("great", null, 0, 20);
        assertThat(result.getItems()).extracting("name").contains("Active Widget");
    }

    @Test
    void listProducts_filterByCategory() {
        PagedResponse<ProductResponse> result = catalogService.listProducts(null, "widgets", 0, 20);
        assertThat(result.getItems()).extracting("name").contains("Active Widget");
        assertThat(result.getItems()).extracting("name").doesNotContain("Deleted Gadget");
    }

    @Test
    void getProduct_existingActive_returnsAllFields() {
        ProductResponse r = catalogService.getProduct(activeProduct.getId());
        assertThat(r.getName()).isEqualTo("Active Widget");
        assertThat(r.getDescription()).isEqualTo("A great widget");
        assertThat(r.getPrice()).isEqualByComparingTo("29.99");
        assertThat(r.getStockQty()).isEqualTo(10);
        assertThat(r.getCategory()).isEqualTo("widgets");
    }

    @Test
    void getProduct_inactiveProduct_throws404() {
        assertThatThrownBy(() -> catalogService.getProduct(inactiveProduct.getId()))
                .isInstanceOf(BusinessException.class)
                .extracting("status").isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void createProduct_roundTrip() {
        ProductRequest req = new ProductRequest();
        req.setName("New Gizmo");
        req.setDescription("Shiny");
        req.setPrice(new BigDecimal("49.00"));
        req.setStockQty(100);
        req.setCategory("gizmos");

        ProductResponse created = catalogService.createProduct(req);
        assertThat(created.getId()).isNotNull();

        ProductResponse fetched = catalogService.getProduct(created.getId());
        assertThat(fetched.getName()).isEqualTo("New Gizmo");
        assertThat(fetched.getPrice()).isEqualByComparingTo("49.00");
    }

    @Test
    void updateProduct_partialUpdate_onlyChangesGivenFields() {
        ProductUpdateRequest req = new ProductUpdateRequest();
        req.setPrice(new BigDecimal("19.99"));

        ProductResponse updated = catalogService.updateProduct(activeProduct.getId(), req);
        assertThat(updated.getPrice()).isEqualByComparingTo("19.99");
        assertThat(updated.getName()).isEqualTo("Active Widget"); // unchanged
        assertThat(updated.getStockQty()).isEqualTo(10);           // unchanged
    }

    @Test
    void deleteProduct_softDeletes() {
        catalogService.deleteProduct(activeProduct.getId());

        assertThatThrownBy(() -> catalogService.getProduct(activeProduct.getId()))
                .isInstanceOf(BusinessException.class)
                .extracting("status").isEqualTo(HttpStatus.NOT_FOUND);

        // Row still exists in DB
        Product raw = productRepository.findById(activeProduct.getId()).orElseThrow();
        assertThat(raw.getIsActive()).isFalse();
    }
}
