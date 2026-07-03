package com.ecommerce;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Main entry point for the E-Commerce API.
 * Validates database connectivity on startup and terminates with non-zero exit code if unreachable.
 * Requirement 9.3: Log DB connection failure at startup and exit with non-zero code if unreachable.
 */
@SpringBootApplication
public class EcommerceApplication {

    private static final Logger logger = LoggerFactory.getLogger(EcommerceApplication.class);

    public static void main(String[] args) {
        ConfigurableApplicationContext context = null;
        try {
            context = SpringApplication.run(EcommerceApplication.class, args);
            
            // Verify database connectivity
            JdbcTemplate jdbc = context.getBean(JdbcTemplate.class);
            jdbc.execute("SELECT 1");
            logger.info("Database connection verified successfully.");
            
        } catch (Exception e) {
            logger.error("FATAL: Database connection failed at startup. The application will now terminate.", e);
            if (context != null) {
                SpringApplication.exit(context, () -> 1);
            }
            System.exit(1);
        }
    }
}
