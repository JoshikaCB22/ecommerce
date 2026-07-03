package com.ecommerce;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

/**
 * Smoke test that verifies the Spring application context loads successfully.
 * Uses H2 in-memory database to avoid requiring an external DB during tests.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(locations = "classpath:application-test.properties")
class EcommerceApplicationTests {

    @Test
    void contextLoads() {
        // Passes if the application context starts without errors
    }
}
