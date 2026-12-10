package com.amazon.mvp.config;

import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Re-enables migration-provided demo rows for integration tests only. */
@Component
@Profile("test")
public class TestDemoFixturesInitializer implements ApplicationRunner {

    private static final List<String> DEMO_EMAILS = List.of("buyer@amazonmvp.com", "admin@amazonmvp.com");
    private static final List<String> DEMO_SKUS = List.of(
            "ELC-1001", "ELC-1002", "ELC-1003", "ELC-1004", "ELC-1005",
            "FSH-2001", "FSH-2002", "FSH-2003", "FSH-2004", "FSH-2005",
            "HMK-3001", "HMK-3002", "HMK-3003", "HMK-3004", "HMK-3005",
            "BOK-4001", "BOK-4002", "BOK-4003", "BOK-4004", "BOK-4005",
            "APL-5001", "APL-5002", "APL-5003", "APL-5004");

    private final JdbcTemplate jdbcTemplate;

    public TestDemoFixturesInitializer(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        jdbcTemplate.update("UPDATE users SET enabled = TRUE WHERE email IN (?, ?)",
                DEMO_EMAILS.get(0), DEMO_EMAILS.get(1));
        String placeholders = String.join(",", java.util.Collections.nCopies(DEMO_SKUS.size(), "?"));
        jdbcTemplate.update("UPDATE products SET active = TRUE WHERE sku IN (" + placeholders + ")",
                DEMO_SKUS.toArray());
    }
}
