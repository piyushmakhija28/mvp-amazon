package com.amazon.mvp.config;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
@DisplayName("Dev demo account initialization")
class DevDemoAccountsInitializerTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Test
    @DisplayName("overrides the documented demo admin password only when configured and stores a hash")
    void shouldHashConfiguredDemoAdminPassword() {
        String password = "Local-Admin-Password-2026!";
        org.mockito.BDDMockito.given(passwordEncoder.encode(password)).willReturn("bcrypt-hash");
        DevDemoAccountsInitializer initializer = new DevDemoAccountsInitializer(
                jdbcTemplate, passwordEncoder, password);

        initializer.run(new DefaultApplicationArguments(new String[0]));

        then(jdbcTemplate).should().update(
                eq("UPDATE users SET password_hash = ? WHERE email = ? AND role = 'ADMIN'"),
                eq("bcrypt-hash"), eq("admin@amazonmvp.com"));
        then(passwordEncoder).should().encode(password);
    }

    @Test
    @DisplayName("leaves default dev credentials untouched when no password override is configured")
    void shouldPreserveDefaultDemoPasswordWhenUnset() {
        DevDemoAccountsInitializer initializer = new DevDemoAccountsInitializer(jdbcTemplate, passwordEncoder, "");

        initializer.run(new DefaultApplicationArguments(new String[0]));

        then(passwordEncoder).should(never()).encode(org.mockito.ArgumentMatchers.anyString());
        then(jdbcTemplate).should(never()).update(
                org.mockito.ArgumentMatchers.contains("password_hash = ?"), org.mockito.ArgumentMatchers.<Object[]>any());
    }

    @Test
    @DisplayName("rejects weak or BCrypt-incompatible dev admin overrides")
    void shouldRejectUnsafePasswordOverride() {
        assertThatThrownBy(() -> new DevDemoAccountsInitializer(jdbcTemplate, passwordEncoder, "weak"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("DEV_DEMO_ADMIN_PASSWORD must be at least 16 characters and at most 72 UTF-8 bytes");
        assertThatThrownBy(() -> new DevDemoAccountsInitializer(
                        jdbcTemplate, passwordEncoder, "अ".repeat(25)))
                .isInstanceOf(IllegalStateException.class);
    }
}
