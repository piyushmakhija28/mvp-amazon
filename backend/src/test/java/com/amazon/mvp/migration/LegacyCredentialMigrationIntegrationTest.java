package com.amazon.mvp.migration;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.ResultSetMetaData;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/** Verifies a populated V5 installation upgrades safely through the credential-hardening migrations. */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Legacy Credential Migration Integration Tests")
class LegacyCredentialMigrationIntegrationTest {

    @Autowired
    private DataSource dataSource;

    @Test
    @DisplayName("should invalidate legacy auth secrets and safely unwind a pending OTP order")
    void shouldUpgradeRepresentativeVersionFiveData() {
        String schema = "migration_" + UUID.randomUUID().toString().replace("-", "").toLowerCase(Locale.ROOT);
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        String prefix = '"' + schema + '"' + ".";
        try {
            Flyway.configure()
                    .dataSource(dataSource)
                    .schemas(schema)
                    .defaultSchema(schema)
                    .locations("classpath:db/migration")
                    .target(MigrationVersion.fromVersion("5"))
                    .load()
                    .migrate();

            Long userId = jdbc.queryForObject(
                    "SELECT id FROM " + prefix + "users WHERE email = 'buyer@amazonmvp.com'", Long.class);
            Long productId = jdbc.queryForObject(
                    "SELECT id FROM " + prefix + "products WHERE sku = 'ELC-1001'", Long.class);
            jdbc.update("UPDATE " + prefix + "products SET hsn_code = '85183000' WHERE id = ?", productId);
            int stockBefore = jdbc.queryForObject(
                    "SELECT stock_quantity FROM " + prefix + "products WHERE id = ?", Integer.class, productId);
            LocalDateTime now = LocalDateTime.now();

            jdbc.update("INSERT INTO " + prefix + "refresh_tokens (token, user_id, expires_at, revoked) VALUES (?, ?, ?, FALSE)",
                    "legacy-refresh-secret", userId, now.plusDays(1));
            jdbc.update("INSERT INTO " + prefix + "two_factor_challenges (id, user_id, otp_code, expires_at) VALUES (?, ?, ?, ?)",
                    "legacy-challenge", userId, "123456", now.plusMinutes(5));
            jdbc.update("""
                    INSERT INTO %sorders (order_number, user_id, status, subtotal, cgst_amount, sgst_amount,
                        shipping_fee, grand_total, shipping_full_name, shipping_phone, shipping_line1, shipping_city,
                        shipping_state, shipping_postal_code, shipping_country, created_at, updated_at)
                    VALUES ('MIGRATION-ORDER', ?, 'PAYMENT_PENDING', 4999, 0, 0, 0, 4999,
                        'Migration Buyer', '+919876543210', 'Test Street', 'Bengaluru', 'Karnataka', '560038',
                        'India', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    """.formatted(prefix), userId);
            Long orderId = jdbc.queryForObject(
                    "SELECT id FROM " + prefix + "orders WHERE order_number = 'MIGRATION-ORDER'", Long.class);
            jdbc.update("""
                    INSERT INTO %sorder_items (order_id, product_id, product_title, sku, quantity, unit_price,
                        gst_amount, line_total, created_at, updated_at)
                    VALUES (?, ?, 'Migration product', 'ELC-1001', 2, 2499.50, 0, 4999, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    """.formatted(prefix), orderId, productId);

            jdbc.update("""
                    INSERT INTO %sorders (order_number, user_id, status, subtotal, cgst_amount, sgst_amount,
                        shipping_fee, grand_total, shipping_full_name, shipping_phone, shipping_line1, shipping_city,
                        shipping_state, shipping_postal_code, shipping_country, created_at, updated_at)
                    VALUES ('LEGACY-INVOICED-ORDER', ?, 'PAID', 4999, 449.91, 449.91, 0, 5898.82,
                        'Historical Buyer', '+919876543210', 'Legacy Street', 'Bengaluru', 'Karnataka', '560038',
                        'India', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    """.formatted(prefix), userId);
            Long legacyInvoiceOrderId = jdbc.queryForObject(
                    "SELECT id FROM " + prefix + "orders WHERE order_number = 'LEGACY-INVOICED-ORDER'", Long.class);
            jdbc.update("""
                    INSERT INTO %sorder_items (order_id, product_id, product_title, sku, quantity, unit_price,
                        gst_amount, line_total, created_at, updated_at)
                    VALUES (?, ?, 'Legacy Product Snapshot', 'ELC-1001', 2, 2499.50, 899.82, 5898.82,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    """.formatted(prefix), legacyInvoiceOrderId, productId);
            jdbc.update("""
                    INSERT INTO %sinvoices (invoice_number, order_id, gstin, subtotal, cgst_amount, sgst_amount,
                        grand_total, issued_at, created_at, updated_at)
                    VALUES ('INV-LEGACY-1', ?, '29AABCA1234F1Z5', 4999, 449.91, 449.91, 5898.82,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    """.formatted(prefix), legacyInvoiceOrderId);
            jdbc.update("""
                    INSERT INTO %spayment_transactions (transaction_id, order_id, user_id, payment_method, status,
                        amount, idempotency_key, otp_code, otp_expires_at, created_at, updated_at)
                    VALUES ('MIGRATION-TXN', ?, ?, 'CARD', 'OTP_REQUIRED', 4999, 'MIGRATION-IDEMPOTENCY',
                        '654321', CURRENT_TIMESTAMP + INTERVAL '5' MINUTE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    """.formatted(prefix), orderId, userId);

            Flyway.configure()
                    .dataSource(dataSource)
                    .schemas(schema)
                    .defaultSchema(schema)
                    .locations("classpath:db/migration")
                    .load()
                    .migrate();

            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM " + prefix + "refresh_tokens", Long.class)).isZero();
            assertThat(jdbc.queryForMap("SELECT consumed, locked, otp_hash FROM " + prefix
                    + "two_factor_challenges WHERE id = 'legacy-challenge'"))
                    .containsEntry("CONSUMED", true)
                    .containsEntry("LOCKED", true)
                    .containsEntry("OTP_HASH", "INVALID");
            assertColumnAbsent(jdbc, prefix + "refresh_tokens", "token");
            assertColumnAbsent(jdbc, prefix + "two_factor_challenges", "otp_code");
            assertColumnAbsent(jdbc, prefix + "payment_transactions", "otp_code");
            assertColumnAbsent(jdbc, prefix + "payments", "otp_code");

            assertThat(jdbc.queryForObject("SELECT status FROM " + prefix
                    + "payment_transactions WHERE transaction_id = 'MIGRATION-TXN'", String.class))
                    .isEqualTo("FAILED");
            assertThat(jdbc.queryForObject("SELECT status FROM " + prefix
                    + "orders WHERE id = ?", String.class, orderId)).isEqualTo("CANCELLED");
            assertThat(jdbc.queryForObject("SELECT stock_quantity FROM " + prefix
                    + "products WHERE id = ?", Integer.class, productId)).isEqualTo(stockBefore);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM " + prefix
                    + "order_timeline WHERE order_id = ? AND status = 'CANCELLED'", Long.class, orderId)).isEqualTo(1L);
            assertThat(jdbc.queryForMap("SELECT seller_name, buyer_name, buyer_phone, place_of_supply, shipping_fee "
                    + "FROM " + prefix + "invoices WHERE invoice_number = 'INV-LEGACY-1'"))
                    .containsEntry("SELLER_NAME", "Seller details unavailable (legacy invoice)")
                    .containsEntry("BUYER_NAME", "Historical Buyer")
                    .containsEntry("BUYER_PHONE", "+919876543210")
                    .containsEntry("PLACE_OF_SUPPLY", "Karnataka");
            assertThat(jdbc.queryForMap("SELECT product_title, hsn_code, quantity, taxable_amount, gst_rate_percent, "
                    + "cgst_amount, sgst_amount, line_total FROM " + prefix
                    + "invoice_lines WHERE invoice_id = (SELECT id FROM " + prefix
                    + "invoices WHERE invoice_number = 'INV-LEGACY-1')"))
                    .containsEntry("PRODUCT_TITLE", "Legacy Product Snapshot")
                    .containsEntry("HSN_CODE", "85183000")
                    .containsEntry("QUANTITY", 2)
                    .containsEntry("TAXABLE_AMOUNT", new java.math.BigDecimal("4999.00"))
                    .containsEntry("GST_RATE_PERCENT", new java.math.BigDecimal("18.00"))
                    .containsEntry("CGST_AMOUNT", new java.math.BigDecimal("449.91"))
                    .containsEntry("SGST_AMOUNT", new java.math.BigDecimal("449.91"))
                    .containsEntry("LINE_TOTAL", new java.math.BigDecimal("5898.82"));
        } finally {
            jdbc.execute("DROP SCHEMA IF EXISTS \"" + schema + "\" CASCADE");
        }
    }

    @Test
    @DisplayName("should disable demo accounts and catalog rows when upgrading to V17")
    void shouldDisablePublishedDemoDataForProduction() {
        String schema = "seed_hardening_" + UUID.randomUUID().toString().replace("-", "").toLowerCase(Locale.ROOT);
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        String prefix = '"' + schema + '"' + ".";
        try {
            Flyway.configure()
                    .dataSource(dataSource)
                    .schemas(schema)
                    .defaultSchema(schema)
                    .locations("classpath:db/migration")
                    .target(MigrationVersion.fromVersion("16"))
                    .load()
                    .migrate();
            assertThat(jdbc.queryForObject("SELECT enabled FROM " + prefix
                    + "users WHERE email = 'admin@amazonmvp.com'", Boolean.class)).isTrue();
            assertThat(jdbc.queryForObject("SELECT active FROM " + prefix
                    + "products WHERE sku = 'ELC-1001'", Boolean.class)).isTrue();

            Flyway.configure()
                    .dataSource(dataSource)
                    .schemas(schema)
                    .defaultSchema(schema)
                    .locations("classpath:db/migration")
                    .load()
                    .migrate();

            assertThat(jdbc.queryForObject("SELECT enabled FROM " + prefix
                    + "users WHERE email = 'admin@amazonmvp.com'", Boolean.class)).isFalse();
            assertThat(jdbc.queryForObject("SELECT enabled FROM " + prefix
                    + "users WHERE email = 'buyer@amazonmvp.com'", Boolean.class)).isFalse();
            assertThat(jdbc.queryForObject("SELECT active FROM " + prefix
                    + "products WHERE sku = 'ELC-1001'", Boolean.class)).isFalse();
        } finally {
            jdbc.execute("DROP SCHEMA IF EXISTS \"" + schema + "\" CASCADE");
        }
    }

    @Test
    @DisplayName("should tag existing V25 OTP payloads with the legacy decryption key during V26 upgrade")
    void shouldPreserveLegacyOtpOutboxKeyIdentity() {
        String schema = "otp_key_rotation_" + UUID.randomUUID().toString().replace("-", "").toLowerCase(Locale.ROOT);
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        String prefix = '"' + schema + '"' + ".";
        String outboxId = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();
        try {
            Flyway.configure()
                    .dataSource(dataSource)
                    .schemas(schema)
                    .defaultSchema(schema)
                    .locations("classpath:db/migration")
                    .target(MigrationVersion.fromVersion("25"))
                    .load()
                    .migrate();

            jdbc.update("""
                    INSERT INTO %sotp_delivery_outbox (
                        id, recipient, purpose, encrypted_code, reference_type, reference_id,
                        expected_code_hash, expires_at, status, attempt_count, next_attempt_at,
                        version, created_at, updated_at)
                    VALUES (?, 'legacy@example.test', 'sign in', 'legacy-ciphertext',
                        'TWO_FACTOR_CHALLENGE', 'old-challenge', 'bcrypt-hash', ?, 'PENDING', 0, ?,
                        0, ?, ?)
                    """.formatted(prefix), outboxId, now.plusMinutes(5), now, now, now);

            Flyway.configure()
                    .dataSource(dataSource)
                    .schemas(schema)
                    .defaultSchema(schema)
                    .locations("classpath:db/migration")
                    .load()
                    .migrate();

            assertThat(jdbc.queryForObject("SELECT encryption_key_id FROM " + prefix
                    + "otp_delivery_outbox WHERE id = ?", String.class, outboxId)).isEqualTo("legacy");
        } finally {
            jdbc.execute("DROP SCHEMA IF EXISTS \"" + schema + "\" CASCADE");
        }
    }

    private void assertColumnAbsent(JdbcTemplate jdbc, String table, String column) {
        jdbc.query("SELECT * FROM " + table + " WHERE 1 = 0", resultSet -> {
            ResultSetMetaData metadata = resultSet.getMetaData();
            for (int index = 1; index <= metadata.getColumnCount(); index++) {
                assertThat(metadata.getColumnLabel(index).toLowerCase(Locale.ROOT)).isNotEqualTo(column);
            }
        });
    }
}
