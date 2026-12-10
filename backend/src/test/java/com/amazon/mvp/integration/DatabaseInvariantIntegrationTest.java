package com.amazon.mvp.integration;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/** Verifies core domain CHECK constraints against the configured relational database. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Database domain invariant integration tests")
class DatabaseInvariantIntegrationTest extends IntegrationTestSupport {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("should reject invalid persisted product, cart, and review values")
    void shouldRejectInvalidProductCartAndReviewValues() {
        Long productId = findProductId("ELC-1001");
        List<String> invalidProductUpdates = List.of(
                "UPDATE products SET price = 0 WHERE id = ?",
                "UPDATE products SET mrp = 4998 WHERE id = ?",
                "UPDATE products SET stock_quantity = -1 WHERE id = ?",
                "UPDATE products SET average_rating = 5.1 WHERE id = ?",
                "UPDATE products SET review_count = -1 WHERE id = ?",
                "UPDATE products SET gst_rate_percent = 100.01 WHERE id = ?",
                "UPDATE products SET hsn_code = 'ABCD' WHERE id = ?",
                "UPDATE products SET hsn_code = '12345' WHERE id = ?",
                "UPDATE products SET hsn_code = '123456789' WHERE id = ?");
        invalidProductUpdates.forEach(sql -> assertConstraintViolation(() -> jdbcTemplate.update(sql, productId)));

        Long userId = createTestUser();
        assertConstraintViolation(() -> jdbcTemplate.update(
                "INSERT INTO cart_items (user_id, product_id, quantity, created_at, updated_at) "
                        + "VALUES (?, ?, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", userId, productId));
        assertConstraintViolation(() -> jdbcTemplate.update(
                "INSERT INTO reviews (product_id, user_id, rating, title, comment, verified_purchase, created_at, updated_at) "
                        + "VALUES (?, ?, 6, 'Invalid rating', 'Constraint test', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
                productId, userId));
    }

    @Test
    @DisplayName("should reject negative order totals and invalid persisted order item quantities")
    void shouldRejectInvalidOrderAndOrderItemValues() {
        Long productId = findProductId("ELC-1001");
        Long userId = createTestUser();
        Long orderId = createTestOrder(userId);

        List<String> invalidOrderUpdates = List.of(
                "UPDATE orders SET subtotal = -1 WHERE id = ?",
                "UPDATE orders SET cgst_amount = -1 WHERE id = ?",
                "UPDATE orders SET sgst_amount = -1 WHERE id = ?",
                "UPDATE orders SET igst_amount = -1 WHERE id = ?",
                "UPDATE orders SET shipping_fee = -1 WHERE id = ?",
                "UPDATE orders SET grand_total = -1 WHERE id = ?");
        invalidOrderUpdates.forEach(sql -> assertConstraintViolation(() -> jdbcTemplate.update(sql, orderId)));

        jdbcTemplate.update(
                "INSERT INTO order_items (order_id, product_id, product_title, sku, quantity, unit_price, taxable_amount, "
                        + "gst_rate_percent, cgst_rate_percent, sgst_rate_percent, igst_rate_percent, gst_amount, "
                        + "cgst_amount, sgst_amount, igst_amount, line_total, created_at, updated_at) "
                        + "VALUES (?, ?, 'Constraint Test Product', 'ELC-1001', 1, 10, 10, 18, 9, 9, 0, 1.8, 0.90, 0.90, 0, 11.8, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
                orderId, productId);
        assertConstraintViolation(() -> jdbcTemplate.update(
                "UPDATE order_items SET quantity = 21 WHERE order_id = ?", orderId));
        assertConstraintViolation(() -> jdbcTemplate.update(
                "UPDATE order_items SET unit_price = -1 WHERE order_id = ?", orderId));
        assertConstraintViolation(() -> jdbcTemplate.update(
                "UPDATE order_items SET gst_rate_percent = 100.01 WHERE order_id = ?", orderId));
        assertConstraintViolation(() -> jdbcTemplate.update(
                "UPDATE order_items SET igst_amount = 1.00 WHERE order_id = ?", orderId));

        String invoiceNumber = "INV-CHECK-" + UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO invoices (invoice_number, order_id, gstin, seller_name, seller_address, buyer_name,
                    buyer_phone, shipping_address, place_of_supply, subtotal, cgst_amount, sgst_amount, igst_amount,
                    shipping_fee, grand_total, issued_at, created_at, updated_at)
                VALUES (?, ?, '29AABCA1234F1Z5', 'Seller', 'Seller Road', 'Buyer', '+919876543210',
                    'Buyer Road', 'Karnataka', 10, 0.90, 0.90, 0, 0, 11.8,
                    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, invoiceNumber, orderId);
        Long invoiceId = jdbcTemplate.queryForObject(
                "SELECT id FROM invoices WHERE invoice_number = ?", Long.class, invoiceNumber);
        jdbcTemplate.update("""
                INSERT INTO invoice_lines (invoice_id, product_id, product_title, sku, hsn_code, quantity, unit_price,
                    taxable_amount, gst_rate_percent, cgst_rate_percent, sgst_rate_percent, igst_rate_percent,
                    gst_amount, cgst_amount, sgst_amount, igst_amount, line_total, created_at, updated_at)
                VALUES (?, ?, 'Invoice Constraint Product', 'ELC-1001', '85183000', 1, 10, 10, 18, 9, 9, 0,
                    1.8, 0.90, 0.90, 0, 11.8, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, invoiceId, productId);
        assertConstraintViolation(() -> jdbcTemplate.update(
                "UPDATE invoice_lines SET quantity = 21 WHERE invoice_id = ?", invoiceId));
        assertConstraintViolation(() -> jdbcTemplate.update(
                "UPDATE invoice_lines SET cgst_amount = 1.80 WHERE invoice_id = ?", invoiceId));
    }

    @Test
    @DisplayName("should reject inventory reservations that do not match their order line identity and quantity")
    void shouldRejectReservationOrderProductAndQuantityMismatches() {
        Long productId = findProductId("ELC-1001");
        Long otherProductId = findProductId("ELC-1002");
        Long userId = createTestUser();
        Long orderId = createTestOrder(userId);
        Long otherOrderId = createTestOrder(userId);
        Long orderItemId = createTestOrderItem(orderId, productId, "ELC-1001", 1);

        assertConstraintViolation(() -> insertInventoryReservation(otherOrderId, orderItemId, productId, 1));
        assertConstraintViolation(() -> insertInventoryReservation(orderId, orderItemId, otherProductId, 1));
        assertConstraintViolation(() -> insertInventoryReservation(orderId, orderItemId, productId, 2));
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM inventory_reservations WHERE order_item_id = ?", Long.class, orderItemId))
                .isZero();
    }

    @Test
    @DisplayName("should bound payment and authentication challenge attempt counters")
    void shouldBoundOtpAndPaymentCounters() {
        Long userId = createTestUser();
        Long orderId = createTestOrder(userId);
        String suffix = UUID.randomUUID().toString();
        jdbcTemplate.update(
                "INSERT INTO payment_transactions (transaction_id, order_id, user_id, payment_method, status, amount, "
                        + "idempotency_key, created_at, updated_at) VALUES (?, ?, ?, 'UPI', 'OTP_REQUIRED', 10, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
                "constraint-tx-" + suffix, orderId, userId, "constraint-key-" + suffix);
        assertConstraintViolation(() -> jdbcTemplate.update(
                "UPDATE payment_transactions SET amount = 0 WHERE transaction_id = ?", "constraint-tx-" + suffix));
        assertConstraintViolation(() -> jdbcTemplate.update(
                "UPDATE payment_transactions SET attempt_count = 4 WHERE transaction_id = ?", "constraint-tx-" + suffix));

        String challengeId = "constraint-" + suffix;
        jdbcTemplate.update(
                "INSERT INTO two_factor_challenges (id, user_id, otp_hash, expires_at, consumed, attempt_count, locked, resend_count) "
                        + "VALUES (?, ?, 'INVALID', ?, FALSE, 0, FALSE, 0)",
                challengeId, userId, Timestamp.valueOf(LocalDateTime.now().plusMinutes(5)));
        assertConstraintViolation(() -> jdbcTemplate.update(
                "UPDATE two_factor_challenges SET attempt_count = 4 WHERE id = ?", challengeId));
        assertConstraintViolation(() -> jdbcTemplate.update(
                "UPDATE two_factor_challenges SET resend_count = 4 WHERE id = ?", challengeId));
    }

    @Test
    @DisplayName("should allow at most one default address per user at the database boundary")
    void shouldRejectDuplicateDefaultAddresses() {
        Long userId = createTestUser();
        jdbcTemplate.update("""
                INSERT INTO addresses (user_id, default_user_id, full_name, phone, line1, city, state, postal_code, country,
                    is_default, created_at, updated_at)
                VALUES (?, ?, 'Default Address', '+919876543210', 'Test Road', 'Bengaluru', 'Karnataka',
                    '560038', 'India', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, userId, userId);
        assertConstraintViolation(() -> jdbcTemplate.update("""
                INSERT INTO addresses (user_id, default_user_id, full_name, phone, line1, city, state, postal_code, country,
                    is_default, created_at, updated_at)
                VALUES (?, ?, 'Second Default', '+919876543211', 'Other Road', 'Bengaluru', 'Karnataka',
                    '560039', 'India', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, userId, userId));
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM addresses WHERE user_id = ? AND is_default = TRUE", Long.class, userId))
                .isEqualTo(1L);
    }

    @Test
    @DisplayName("should reject non-Indian postal codes at the database boundary")
    void shouldRejectInvalidIndianPostalCodes() {
        Long userId = createTestUser();
        jdbcTemplate.update("""
                INSERT INTO addresses (user_id, full_name, phone, line1, city, state, postal_code, country,
                    is_default, created_at, updated_at)
                VALUES (?, 'Postal Test', '+919876543210', 'Test Road', 'Bengaluru', 'Karnataka',
                    '560001', 'India', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, userId);
        Long addressId = jdbcTemplate.queryForObject(
                "SELECT id FROM addresses WHERE user_id = ?", Long.class, userId);

        for (String invalidPin : List.of("12345", "012345", "1234567", "ABC123", "12 3456")) {
            assertConstraintViolation(() -> jdbcTemplate.update(
                    "UPDATE addresses SET postal_code = ? WHERE id = ?", invalidPin, addressId));
        }
        assertThat(jdbcTemplate.queryForObject(
                "SELECT postal_code FROM addresses WHERE id = ?", String.class, addressId))
                .isEqualTo("560001");
    }

    private Long findProductId(String sku) {
        return productRepository.findBySkuIgnoreCase(sku)
                .map(product -> product.getId())
                .orElseThrow(() -> new IllegalStateException("Expected seeded product: " + sku));
    }

    private Long createTestUser() {
        String email = "db-check-" + UUID.randomUUID() + "@example.com";
        jdbcTemplate.update(
                "INSERT INTO users (full_name, email, password_hash, role, two_factor_enabled, enabled, created_at, updated_at) "
                        + "VALUES ('Constraint Test', ?, 'not-a-login-secret', 'CUSTOMER', FALSE, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
                email);
        return jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    private Long createTestOrder(Long userId) {
        String orderNumber = "CHECK-" + UUID.randomUUID().toString().replace("-", "");
        BigDecimal amount = new BigDecimal("10.00");
        jdbcTemplate.update(
                "INSERT INTO orders (order_number, user_id, status, subtotal, cgst_amount, sgst_amount, igst_amount, "
                        + "shipping_fee, grand_total, shipping_full_name, shipping_phone, shipping_line1, shipping_city, "
                        + "shipping_state, shipping_postal_code, shipping_country, created_at, updated_at) "
                        + "VALUES (?, ?, 'PAYMENT_PENDING', ?, 0, 0, 0, 0, ?, 'Constraint Test', '+919876543210', "
                        + "'Test Road', 'Bengaluru', 'Karnataka', '560038', 'India', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
                orderNumber, userId, amount, amount);
        return jdbcTemplate.queryForObject("SELECT id FROM orders WHERE order_number = ?", Long.class, orderNumber);
    }

    private Long createTestOrderItem(Long orderId, Long productId, String sku, int quantity) {
        jdbcTemplate.update("""
                INSERT INTO order_items (order_id, product_id, product_title, sku, quantity, unit_price,
                    taxable_amount, gst_rate_percent, cgst_rate_percent, sgst_rate_percent, igst_rate_percent,
                    gst_amount, cgst_amount, sgst_amount, igst_amount, line_total, created_at, updated_at)
                VALUES (?, ?, 'Reservation Constraint Product', ?, ?, 10, ?, 18, 9, 9, 0,
                    ?, ?, ?, 0, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, orderId, productId, sku, quantity, BigDecimal.TEN.multiply(BigDecimal.valueOf(quantity)),
                new BigDecimal("1.80").multiply(BigDecimal.valueOf(quantity)),
                new BigDecimal("0.90").multiply(BigDecimal.valueOf(quantity)),
                new BigDecimal("0.90").multiply(BigDecimal.valueOf(quantity)),
                new BigDecimal("11.80").multiply(BigDecimal.valueOf(quantity)));
        return jdbcTemplate.queryForObject(
                "SELECT id FROM order_items WHERE order_id = ? AND product_id = ? AND sku = ?",
                Long.class, orderId, productId, sku);
    }

    private void insertInventoryReservation(Long orderId, Long orderItemId, Long productId, int quantity) {
        jdbcTemplate.update("""
                INSERT INTO inventory_reservations (order_id, order_item_id, product_id, quantity, status,
                    expires_at, version, created_at, updated_at)
                VALUES (?, ?, ?, ?, 'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, orderId, orderItemId, productId, quantity);
    }

    private void assertConstraintViolation(Runnable write) {
        assertThatThrownBy(write::run).isInstanceOf(DataIntegrityViolationException.class);
    }
}
