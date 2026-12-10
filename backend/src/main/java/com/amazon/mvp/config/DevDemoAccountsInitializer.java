package com.amazon.mvp.config;

import java.util.List;
import java.nio.charset.StandardCharsets;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Keeps the documented seeded accounts available only in the explicitly local development profile. */
@Component
@Profile("dev")
public class DevDemoAccountsInitializer implements ApplicationRunner {

    private static final List<String> DEMO_EMAILS = List.of("buyer@amazonmvp.com", "admin@amazonmvp.com");
    private static final String DEMO_ADMIN_EMAIL = "admin@amazonmvp.com";
    private static final String[] DEMO_SKUS = {
        "ELC-1001", "ELC-1002", "ELC-1003", "ELC-1004", "ELC-1005",
        "FSH-2001", "FSH-2002", "FSH-2003", "FSH-2004", "FSH-2005",
        "HMK-3001", "HMK-3002", "HMK-3003", "HMK-3004", "HMK-3005",
        "BOK-4001", "BOK-4002", "BOK-4003", "BOK-4004", "BOK-4005",
        "APL-5001", "APL-5002", "APL-5003", "APL-5004"
    };

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;
    private final String demoAdminPassword;

    public DevDemoAccountsInitializer(
            JdbcTemplate jdbcTemplate,
            PasswordEncoder passwordEncoder,
            @Value("${app.dev.demo-admin-password:}") String demoAdminPassword) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
        if (demoAdminPassword != null && !demoAdminPassword.isBlank()) {
            int byteLength = demoAdminPassword.getBytes(StandardCharsets.UTF_8).length;
            if (demoAdminPassword.length() < 16 || byteLength > 72) {
                throw new IllegalStateException(
                        "DEV_DEMO_ADMIN_PASSWORD must be at least 16 characters and at most 72 UTF-8 bytes");
            }
        }
        this.demoAdminPassword = demoAdminPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        jdbcTemplate.update("UPDATE users SET enabled = TRUE WHERE email IN (?, ?)",
                DEMO_EMAILS.get(0), DEMO_EMAILS.get(1));
        String placeholders = String.join(",", java.util.Collections.nCopies(DEMO_SKUS.length, "?"));
        jdbcTemplate.update("UPDATE products SET active = TRUE WHERE sku IN (" + placeholders + ")",
                (Object[]) DEMO_SKUS);
        if (demoAdminPassword != null && !demoAdminPassword.isBlank()) {
            jdbcTemplate.update("UPDATE users SET password_hash = ? WHERE email = ? AND role = 'ADMIN'",
                    passwordEncoder.encode(demoAdminPassword), DEMO_ADMIN_EMAIL);
        }
    }
}
