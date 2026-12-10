package com.amazon.mvp.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amazon.mvp.enums.PaymentMethod;
import com.amazon.mvp.form.OrderCreateForm;
import com.amazon.mvp.form.OrderCreateForm.OrderItemForm;
import com.amazon.mvp.form.PaymentInitiateForm;
import com.amazon.mvp.repository.PaymentTransactionRepository;
import com.amazon.mvp.repository.RazorpayWebhookEventRepository;
import com.amazon.mvp.service.impl.RazorpayRefundDispatcher;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MvcResult;

/** Verifies the Razorpay-enabled backend against a local HTTP provider stub and real database transactions. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Razorpay payment integration tests")
class RazorpayPaymentIntegrationTest extends IntegrationTestSupport {

    private static final String KEY_SECRET = "test_razorpay_key_secret";
    private static final String WEBHOOK_SECRET = "test_razorpay_webhook_secret";
    private static final ProviderStub PROVIDER = ProviderStub.start();

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PaymentTransactionRepository paymentRepository;

    @Autowired
    private RazorpayWebhookEventRepository webhookEventRepository;

    @Autowired
    private RazorpayRefundDispatcher refundDispatcher;

    @DynamicPropertySource
    static void razorpayTestConfiguration(DynamicPropertyRegistry registry) {
        registry.add("app.payment.razorpay.enabled", () -> true);
        registry.add("app.payment.razorpay.api-base-url", PROVIDER::baseUrl);
        registry.add("app.payment.razorpay.key-id", () -> "rzp_test_backend_only");
        registry.add("app.payment.razorpay.key-secret", () -> KEY_SECRET);
        registry.add("app.payment.razorpay.webhook-secret", () -> WEBHOOK_SECRET);
    }

    @BeforeEach
    void resetProviderScenario() {
        PROVIDER.resetScenario();
    }

    @Test
    @DisplayName("exposes the enabled Razorpay checkout mode without leaking credentials")
    void shouldExposeProviderModeWithoutSecrets() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/payments/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.razorpayEnabled").value(true))
                .andReturn();
        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContain(KEY_SECRET).doesNotContain("rzp_test_backend_only");
    }

    @AfterAll
    static void stopProvider() {
        PROVIDER.close();
    }

    @Test
    @DisplayName("creates a server-priced provider order and settles only after signature and capture verification")
    void shouldCreateAndSettleCapturedRazorpayPayment() throws Exception {
        Checkout checkout = createProviderCheckout("razorpay-success");
        assertThat(checkout.keyId()).isEqualTo("rzp_test_backend_only");
        assertThat(checkout.amountMinor()).isEqualTo(checkout.orderTotal().movePointRight(2).longValueExact());
        assertThat(checkout.currency()).isEqualTo("INR");
        assertThat(PROVIDER.sawBasicAuthentication()).isTrue();

        PROVIDER.attachPayment(checkout.paymentId(), checkout.providerOrderId());
        PROVIDER.authorizePayment(checkout.paymentId());
        String signature = hmacHex(KEY_SECRET,
                checkout.providerOrderId() + "|" + checkout.paymentId());
        MvcResult verified = mockMvc.perform(post("/api/v1/payments/verify/razorpay")
                        .header("Authorization", bearerToken(checkout.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "razorpayPaymentId", checkout.paymentId(),
                                "razorpayOrderId", checkout.providerOrderId(),
                                "razorpaySignature", signature))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUCCEEDED"))
                .andReturn();

        assertThat(readJson(verified).path("data").path("transactionId").asText())
                .isEqualTo(checkout.transactionId());
        assertThat(PROVIDER.captureCalls()).isEqualTo(1);
        mockMvc.perform(get("/api/v1/orders/{orderId}", checkout.orderId())
                        .header("Authorization", bearerToken(checkout.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"));
        assertThat(paymentRepository.findByTransactionId(checkout.transactionId()).orElseThrow().getProviderPaymentId())
                .isEqualTo(checkout.paymentId());
    }

    @Test
    @DisplayName("rejects forged checkout signatures without changing payment or inventory state")
    void shouldRejectInvalidCheckoutSignature() throws Exception {
        Checkout checkout = createProviderCheckout("razorpay-bad-signature");
        PROVIDER.attachPayment(checkout.paymentId(), checkout.providerOrderId());
        mockMvc.perform(post("/api/v1/payments/verify/razorpay")
                        .header("Authorization", bearerToken(checkout.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "razorpayPaymentId", checkout.paymentId(),
                                "razorpayOrderId", checkout.providerOrderId(),
                                "razorpaySignature", "0".repeat(64)))))
                .andExpect(status().isUnauthorized());

        assertThat(paymentRepository.findByTransactionId(checkout.transactionId()).orElseThrow().getStatus().name())
                .isEqualTo("INITIATED");
        assertThat(PROVIDER.fetchCalls()).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM orders WHERE id = ?", String.class, checkout.orderId()))
                .isEqualTo("PAYMENT_PENDING");
    }

    @Test
    @DisplayName("rejects malformed provider identifiers and signatures before contacting Razorpay")
    void shouldRejectMalformedRazorpayVerificationFields() throws Exception {
        String token = signUpAndAuthenticate("razorpay-invalid-fields");
        mockMvc.perform(post("/api/v1/payments/verify/razorpay")
                        .header("Authorization", bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "razorpayPaymentId", "bad-payment-id",
                                "razorpayOrderId", "bad-order-id",
                                "razorpaySignature", "short-signature"))))
                .andExpect(status().isBadRequest());
        assertThat(PROVIDER.fetchCalls()).isZero();
    }

    @Test
    @DisplayName("moves a captured amount mismatch to reconciliation instead of marking the order paid")
    void shouldReconcileCapturedAmountMismatch() throws Exception {
        Checkout checkout = createProviderCheckout("razorpay-amount-mismatch");
        PROVIDER.attachPayment(checkout.paymentId(), checkout.providerOrderId());
        PROVIDER.mismatchAmountFor(checkout.paymentId());
        String signature = hmacHex(KEY_SECRET, checkout.providerOrderId() + "|" + checkout.paymentId());
        mockMvc.perform(post("/api/v1/payments/verify/razorpay")
                        .header("Authorization", bearerToken(checkout.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "razorpayPaymentId", checkout.paymentId(),
                                "razorpayOrderId", checkout.providerOrderId(),
                                "razorpaySignature", signature))))
                .andExpect(status().isConflict());

        assertThat(paymentRepository.findByTransactionId(checkout.transactionId()).orElseThrow().getStatus().name())
                .isEqualTo("RECONCILIATION");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM orders WHERE id = ?", String.class, checkout.orderId()))
                .isEqualTo("PAYMENT_PENDING");
    }

    @Test
    @DisplayName("accepts a signed captured webhook once and safely acknowledges duplicate delivery")
    void shouldApplyCapturedWebhookIdempotently() throws Exception {
        Checkout checkout = createProviderCheckout("razorpay-webhook");
        byte[] body = objectMapper.writeValueAsBytes(Map.of(
                "event", "payment.captured",
                "payload", Map.of("payment", Map.of("entity", Map.of(
                        "id", checkout.paymentId(),
                        "order_id", checkout.providerOrderId(),
                        "amount", checkout.amountMinor(),
                        "currency", checkout.currency(),
                        "status", "captured",
                        "captured", true)))));
        String signature = hmacHex(WEBHOOK_SECRET, body);
        String eventId = "evt_" + UUID.randomUUID().toString().replace("-", "");

        for (int attempt = 0; attempt < 2; attempt++) {
            mockMvc.perform(post("/api/v1/payments/webhooks/razorpay")
                            .header("X-Razorpay-Event-Id", eventId)
                            .header("X-Razorpay-Signature", signature)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk());
        }

        assertThat(webhookEventRepository.count()).isGreaterThanOrEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM razorpay_webhook_events WHERE event_id = ?", Integer.class, eventId)).isEqualTo(1);
        assertThat(paymentRepository.findByTransactionId(checkout.transactionId()).orElseThrow().getStatus().name())
                .isEqualTo("SUCCEEDED");
        mockMvc.perform(get("/api/v1/orders/{orderId}", checkout.orderId())
                        .header("Authorization", bearerToken(checkout.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"));
    }

    @Test
    @DisplayName("releases reserved inventory when Razorpay reports a failed uncaptured payment")
    void shouldReleaseReservationAfterFailedPaymentWebhook() throws Exception {
        Checkout checkout = createProviderCheckout("razorpay-failed-webhook");
        byte[] body = objectMapper.writeValueAsBytes(Map.of(
                "event", "payment.failed",
                "payload", Map.of("payment", Map.of("entity", Map.of(
                        "id", checkout.paymentId(),
                        "order_id", checkout.providerOrderId(),
                        "amount", checkout.amountMinor(),
                        "currency", checkout.currency(),
                        "status", "failed",
                        "captured", false)))));
        String eventId = "evt_failed_" + UUID.randomUUID().toString().replace("-", "");
        mockMvc.perform(post("/api/v1/payments/webhooks/razorpay")
                        .header("X-Razorpay-Event-Id", eventId)
                        .header("X-Razorpay-Signature", hmacHex(WEBHOOK_SECRET, body))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());

        assertThat(paymentRepository.findByTransactionId(checkout.transactionId()).orElseThrow().getStatus().name())
                .isEqualTo("FAILED");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM inventory_reservations WHERE order_id = ?", String.class, checkout.orderId()))
                .isEqualTo("RELEASED");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM orders WHERE id = ?", String.class, checkout.orderId()))
                .isEqualTo("PAYMENT_PENDING");
    }

    @Test
    @DisplayName("rejects unsigned webhook before persisting an event")
    void shouldRejectInvalidWebhookSignature() throws Exception {
        byte[] body = "{\"event\":\"payment.captured\"}".getBytes(StandardCharsets.UTF_8);
        String eventId = "evt_bad_" + UUID.randomUUID().toString().replace("-", "");
        mockMvc.perform(post("/api/v1/payments/webhooks/razorpay")
                        .header("X-Razorpay-Event-Id", eventId)
                        .header("X-Razorpay-Signature", "0".repeat(64))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM razorpay_webhook_events WHERE event_id = ?", Integer.class, eventId)).isZero();
    }

    @Test
    @DisplayName("durably dispatches a full provider refund after cancellation and reconciles its completion webhook")
    void shouldRefundCapturedPaymentOnOrderCancellation() throws Exception {
        Checkout checkout = createProviderCheckout("razorpay-refund");
        String signature = hmacHex(KEY_SECRET, checkout.providerOrderId() + "|" + checkout.paymentId());
        mockMvc.perform(post("/api/v1/payments/verify/razorpay")
                        .header("Authorization", bearerToken(checkout.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "razorpayPaymentId", checkout.paymentId(),
                                "razorpayOrderId", checkout.providerOrderId(),
                                "razorpaySignature", signature))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/orders/{orderId}/cancel", checkout.orderId())
                        .header("Authorization", bearerToken(checkout.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
        assertThat(PROVIDER.refundCalls()).isZero();
        refundDispatcher.dispatchDueRefunds();
        var refundedPayment = paymentRepository.findByTransactionId(checkout.transactionId()).orElseThrow();
        assertThat(refundedPayment.getStatus().name()).isEqualTo("REFUND_INITIATED");
        assertThat(refundedPayment.getProviderRefundId()).startsWith("rfnd_test");
        assertThat(PROVIDER.refundCalls()).isEqualTo(1);
        assertThat(PROVIDER.sawRefundIdempotency()).isTrue();

        byte[] body = objectMapper.writeValueAsBytes(Map.of(
                "event", "refund.processed",
                "payload", Map.of("refund", Map.of("entity", Map.of(
                        "id", refundedPayment.getProviderRefundId(),
                        "payment_id", checkout.paymentId(),
                        "amount", checkout.amountMinor(),
                        "currency", "INR",
                        "status", "processed")))));
        mockMvc.perform(post("/api/v1/payments/webhooks/razorpay")
                        .header("X-Razorpay-Event-Id", "evt_refund_" + UUID.randomUUID().toString().replace("-", ""))
                        .header("X-Razorpay-Signature", hmacHex(WEBHOOK_SECRET, body))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
        assertThat(paymentRepository.findByTransactionId(checkout.transactionId()).orElseThrow().getStatus().name())
                .isEqualTo("REFUNDED");

        byte[] staleFailure = objectMapper.writeValueAsBytes(Map.of(
                "event", "refund.failed",
                "payload", Map.of("refund", Map.of("entity", Map.of(
                        "id", refundedPayment.getProviderRefundId(),
                        "payment_id", checkout.paymentId(),
                        "amount", checkout.amountMinor(),
                        "currency", "INR",
                        "status", "failed")))));
        mockMvc.perform(post("/api/v1/payments/webhooks/razorpay")
                        .header("X-Razorpay-Event-Id", "evt_refund_late_failure_" + UUID.randomUUID().toString().replace("-", ""))
                        .header("X-Razorpay-Signature", hmacHex(WEBHOOK_SECRET, staleFailure))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(staleFailure))
                .andExpect(status().isOk());
        assertThat(paymentRepository.findByTransactionId(checkout.transactionId()).orElseThrow().getStatus().name())
                .isEqualTo("REFUNDED");
    }

    @Test
    @DisplayName("commits cancellation despite provider outage and retries refund using the stable idempotency key")
    void shouldRetryDurableRefundAfterTemporaryProviderFailure() throws Exception {
        Checkout checkout = createProviderCheckout("razorpay-refund-retry");
        String signature = hmacHex(KEY_SECRET, checkout.providerOrderId() + "|" + checkout.paymentId());
        mockMvc.perform(post("/api/v1/payments/verify/razorpay")
                        .header("Authorization", bearerToken(checkout.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "razorpayPaymentId", checkout.paymentId(),
                                "razorpayOrderId", checkout.providerOrderId(),
                                "razorpaySignature", signature))))
                .andExpect(status().isOk());

        PROVIDER.failNextRefund();
        mockMvc.perform(post("/api/v1/orders/{orderId}/cancel", checkout.orderId())
                        .header("Authorization", bearerToken(checkout.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        var queued = paymentRepository.findByTransactionId(checkout.transactionId()).orElseThrow();
        assertThat(queued.getStatus().name()).isEqualTo("REFUND_INITIATED");
        assertThat(queued.getProviderRefundId()).isNull();
        assertThat(queued.getRefundNextAttemptAt()).isNotNull();
        assertThat(PROVIDER.refundCalls()).isZero();

        jdbcTemplate.update("UPDATE payment_transactions SET refund_lease_until = ? WHERE id = ?",
                java.time.LocalDateTime.now().plusSeconds(30), queued.getId());
        refundDispatcher.dispatchDueRefunds();
        assertThat(PROVIDER.refundCalls()).isZero();
        jdbcTemplate.update("UPDATE payment_transactions SET refund_lease_until = ? WHERE id = ?",
                java.time.LocalDateTime.now().minusSeconds(1), queued.getId());

        refundDispatcher.dispatchDueRefunds();
        var retryScheduled = paymentRepository.findByTransactionId(checkout.transactionId()).orElseThrow();
        assertThat(retryScheduled.getStatus().name()).isEqualTo("REFUND_INITIATED");
        assertThat(retryScheduled.getProviderRefundId()).isNull();
        assertThat(retryScheduled.getRefundAttemptCount()).isEqualTo(1);
        assertThat(retryScheduled.getRefundNextAttemptAt()).isAfter(java.time.LocalDateTime.now());
        assertThat(PROVIDER.refundCalls()).isEqualTo(1);

        jdbcTemplate.update("UPDATE payment_transactions SET refund_next_attempt_at = ? WHERE id = ?",
                java.time.LocalDateTime.now().minusSeconds(1), retryScheduled.getId());
        PROVIDER.loseNextRefundResponse();
        refundDispatcher.dispatchDueRefunds();
        var acceptedButUnacknowledged = paymentRepository.findByTransactionId(checkout.transactionId()).orElseThrow();
        assertThat(acceptedButUnacknowledged.getProviderRefundId()).isNull();
        assertThat(acceptedButUnacknowledged.getRefundAttemptCount()).isEqualTo(2);

        jdbcTemplate.update("UPDATE payment_transactions SET refund_next_attempt_at = ? WHERE id = ?",
                java.time.LocalDateTime.now().minusSeconds(1), acceptedButUnacknowledged.getId());
        refundDispatcher.dispatchDueRefunds();
        var submitted = paymentRepository.findByTransactionId(checkout.transactionId()).orElseThrow();
        assertThat(submitted.getStatus().name()).isEqualTo("REFUND_INITIATED");
        assertThat(submitted.getProviderRefundId()).startsWith("rfnd_test");
        assertThat(submitted.getRefundAttemptCount()).isEqualTo(3);
        assertThat(PROVIDER.refundCalls()).isEqualTo(3);
        assertThat(PROVIDER.refundRetriesUseSameIdempotencyKey()).isTrue();
    }

    @Test
    @DisplayName("stops refund retries at the configured bound and marks the payment for manual reconciliation")
    void shouldMoveExhaustedRefundToReconciliation() throws Exception {
        Checkout checkout = createProviderCheckout("razorpay-refund-exhausted");
        String signature = hmacHex(KEY_SECRET, checkout.providerOrderId() + "|" + checkout.paymentId());
        mockMvc.perform(post("/api/v1/payments/verify/razorpay")
                        .header("Authorization", bearerToken(checkout.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "razorpayPaymentId", checkout.paymentId(),
                                "razorpayOrderId", checkout.providerOrderId(),
                                "razorpaySignature", signature))))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/orders/{orderId}/cancel", checkout.orderId())
                        .header("Authorization", bearerToken(checkout.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());

        int maxAttempts = 8;
        PROVIDER.failRefunds(maxAttempts);
        var payment = paymentRepository.findByTransactionId(checkout.transactionId()).orElseThrow();
        for (int attempt = 0; attempt < maxAttempts; attempt++) {
            jdbcTemplate.update("UPDATE payment_transactions SET refund_next_attempt_at = ? WHERE id = ?",
                    java.time.LocalDateTime.now().minusSeconds(1), payment.getId());
            refundDispatcher.dispatchDueRefunds();
        }

        var reconciled = paymentRepository.findByTransactionId(checkout.transactionId()).orElseThrow();
        assertThat(reconciled.getRefundAttemptCount())
                .isEqualTo(maxAttempts);
        assertThat(reconciled.getStatus().name()).isEqualTo("RECONCILIATION");
        assertThat(reconciled.getRefundNextAttemptAt()).isNull();
        assertThat(PROVIDER.refundCalls())
                .isEqualTo(maxAttempts);
        refundDispatcher.dispatchDueRefunds();
        assertThat(PROVIDER.refundCalls())
                .isEqualTo(maxAttempts);
    }

    private Checkout createProviderCheckout(String prefix) throws Exception {
        String token = signUpAndAuthenticate(prefix);
        Long productId = findSeededProductIdBySku("ELC-1001");
        OrderItemForm item = new OrderItemForm();
        item.setProductId(productId);
        item.setQuantity(1);
        OrderCreateForm orderForm = new OrderCreateForm();
        orderForm.setShippingFullName("Razorpay Test Buyer");
        orderForm.setShippingPhone("+919876543210");
        orderForm.setShippingLine1("Provider Integration Road");
        orderForm.setShippingCity("Bengaluru");
        orderForm.setShippingState("Karnataka");
        orderForm.setShippingPostalCode("560038");
        orderForm.setShippingCountry("India");
        orderForm.setItems(java.util.List.of(item));
        MvcResult orderResult = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderForm)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode orderData = readJson(orderResult).path("data");
        long orderId = orderData.path("id").asLong();
        BigDecimal total = orderData.path("grandTotal").decimalValue();

        PaymentInitiateForm paymentForm = new PaymentInitiateForm();
        paymentForm.setOrderId(orderId);
        paymentForm.setPaymentMethod(PaymentMethod.UPI);
        paymentForm.setIdempotencyKey(prefix + "-" + UUID.randomUUID());
        MvcResult initiated = mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(paymentForm)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("INITIATED"))
                .andExpect(jsonPath("$.data.requiresOtp").value(false))
                .andExpect(jsonPath("$.data.razorpayCheckout.keyId").value("rzp_test_backend_only"))
                .andExpect(jsonPath("$.data.razorpayCheckout.prefillContact").value("+919876543210"))
                .andReturn();
        JsonNode paymentData = readJson(initiated).path("data");
        JsonNode checkout = paymentData.path("razorpayCheckout");
        long amountMinor = checkout.path("amount").asLong();
        assertThat(amountMinor).isEqualTo(total.movePointRight(2).longValueExact());
        String paymentId = "pay_test" + UUID.randomUUID().toString().replace("-", "");
        PROVIDER.attachPayment(paymentId, checkout.path("orderId").asText());
        return new Checkout(token, orderId, paymentData.path("transactionId").asText(),
                checkout.path("orderId").asText(), paymentId, total, amountMinor,
                checkout.path("currency").asText(), checkout.path("keyId").asText());
    }

    private String hmacHex(String secret, String value) throws Exception {
        return hmacHex(secret, value.getBytes(StandardCharsets.UTF_8));
    }

    private JsonNode readJson(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private String hmacHex(String secret, byte[] value) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return java.util.HexFormat.of().formatHex(mac.doFinal(value));
    }

    private record Checkout(
            String accessToken,
            long orderId,
            String transactionId,
            String providerOrderId,
            String paymentId,
            BigDecimal orderTotal,
            long amountMinor,
            String currency,
            String keyId) {}

    private static final class ProviderStub implements AutoCloseable {
        private final HttpServer server;
        private final ObjectMapper mapper = new ObjectMapper();
        private final AtomicInteger orderSequence = new AtomicInteger();
        private final AtomicInteger captureCount = new AtomicInteger();
        private final AtomicInteger refundCount = new AtomicInteger();
        private final AtomicInteger refundFailuresRemaining = new AtomicInteger();
        private final AtomicInteger refundLostResponsesRemaining = new AtomicInteger();
        private final AtomicInteger refundSequence = new AtomicInteger();
        private final AtomicInteger fetchCount = new AtomicInteger();
        private final Map<String, ProviderOrder> orders = new ConcurrentHashMap<>();
        private final Map<String, String> paymentOrders = new ConcurrentHashMap<>();
        private final Map<String, String> refundsByIdempotencyKey = new ConcurrentHashMap<>();
        private final java.util.List<String> refundIdempotencyKeys = new java.util.concurrent.CopyOnWriteArrayList<>();
        private final java.util.Set<String> authorizedPayments = ConcurrentHashMap.newKeySet();
        private final java.util.Set<String> mismatchedPayments = ConcurrentHashMap.newKeySet();
        private volatile boolean refundIdempotencySeen;
        private volatile boolean basicAuthenticationSeen;

        private ProviderStub() throws IOException {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", this::handle);
            server.start();
        }

        static ProviderStub start() {
            try {
                return new ProviderStub();
            } catch (IOException exception) {
                throw new ExceptionInInitializerError(exception);
            }
        }

        String baseUrl() {
            return "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
        }

        void resetScenario() {
            orders.clear();
            paymentOrders.clear();
            authorizedPayments.clear();
            mismatchedPayments.clear();
            captureCount.set(0);
            refundCount.set(0);
            refundFailuresRemaining.set(0);
            refundLostResponsesRemaining.set(0);
            refundIdempotencyKeys.clear();
            refundsByIdempotencyKey.clear();
            fetchCount.set(0);
            basicAuthenticationSeen = false;
            refundIdempotencySeen = false;
        }

        void attachPayment(String paymentId, String orderId) {
            paymentOrders.put(paymentId, orderId);
        }

        void authorizePayment(String paymentId) {
            authorizedPayments.add(paymentId);
        }

        void mismatchAmountFor(String paymentId) {
            mismatchedPayments.add(paymentId);
        }

        void failNextRefund() {
            refundFailuresRemaining.set(1);
        }

        void failRefunds(int count) {
            refundFailuresRemaining.set(count);
        }

        void loseNextRefundResponse() {
            refundLostResponsesRemaining.set(1);
        }

        int captureCalls() {
            return captureCount.get();
        }

        int fetchCalls() {
            return fetchCount.get();
        }

        int refundCalls() {
            return refundCount.get();
        }

        boolean sawRefundIdempotency() {
            return refundIdempotencySeen;
        }

        boolean refundRetriesUseSameIdempotencyKey() {
            return refundIdempotencyKeys.size() >= 2
                    && refundIdempotencyKeys.stream().filter(java.util.Objects::nonNull).distinct().count() == 1;
        }

        boolean sawBasicAuthentication() {
            return basicAuthenticationSeen;
        }

        private void handle(HttpExchange exchange) throws IOException {
            try {
                String path = exchange.getRequestURI().getPath();
                basicAuthenticationSeen |= exchange.getRequestHeaders().getFirst("Authorization") != null;
                if (exchange.getRequestMethod().equals("POST") && path.endsWith("/orders")) {
                    JsonNode request = mapper.readTree(exchange.getRequestBody().readAllBytes());
                    String id = "order_test" + orderSequence.incrementAndGet();
                    long amount = request.path("amount").asLong();
                    String currency = request.path("currency").asText();
                    orders.put(id, new ProviderOrder(amount, currency));
                    respond(exchange, 200, mapper.writeValueAsBytes(Map.of(
                            "id", id, "amount", amount, "currency", currency)));
                    return;
                }
                if (path.contains("/payments/")) {
                    if (exchange.getRequestMethod().equals("POST") && path.endsWith("/refund")) {
                        String paymentId = path.substring(path.lastIndexOf("/payments/") + 10,
                                path.length() - "/refund".length());
                        ProviderOrder order = orders.get(paymentOrders.get(paymentId));
                        if (order == null) {
                            respond(exchange, 404, new byte[0]);
                            return;
                        }
                        refundCount.incrementAndGet();
                        String idempotencyKey = exchange.getRequestHeaders().getFirst("X-Refund-Idempotency");
                        refundIdempotencyKeys.add(idempotencyKey);
                        refundIdempotencySeen = idempotencyKey != null;
                        if (refundFailuresRemaining.getAndUpdate(value -> Math.max(0, value - 1)) > 0) {
                            respond(exchange, 503, mapper.writeValueAsBytes(Map.of("error", "temporary outage")));
                            return;
                        }
                        if (idempotencyKey == null) {
                            respond(exchange, 400, mapper.writeValueAsBytes(Map.of("error", "missing idempotency key")));
                            return;
                        }
                        String refundId = refundsByIdempotencyKey.computeIfAbsent(
                                idempotencyKey, ignored -> "rfnd_test" + refundSequence.incrementAndGet());
                        if (refundLostResponsesRemaining.getAndUpdate(value -> Math.max(0, value - 1)) > 0) {
                            respond(exchange, 502, mapper.writeValueAsBytes(Map.of("error", "response lost after acceptance")));
                            return;
                        }
                        respond(exchange, 200, mapper.writeValueAsBytes(Map.of(
                                "id", refundId,
                                "payment_id", paymentId,
                                "amount", order.amount(),
                                "currency", order.currency(),
                                "status", "pending")));
                        return;
                    }
                    String paymentId = path.substring(path.lastIndexOf('/') + 1);
                    if (exchange.getRequestMethod().equals("POST") && path.endsWith("/capture")) {
                        paymentId = path.substring(path.lastIndexOf("/payments/") + 10, path.length() - "/capture".length());
                        captureCount.incrementAndGet();
                        authorizedPayments.remove(paymentId);
                    } else if (exchange.getRequestMethod().equals("GET")) {
                        fetchCount.incrementAndGet();
                    } else {
                        respond(exchange, 404, new byte[0]);
                        return;
                    }
                    String providerOrderId = paymentOrders.get(paymentId);
                    ProviderOrder order = orders.get(providerOrderId);
                    if (order == null) {
                        respond(exchange, 404, new byte[0]);
                        return;
                    }
                    boolean captured = !authorizedPayments.contains(paymentId);
                    long amount = order.amount() + (mismatchedPayments.contains(paymentId) ? 100 : 0);
                    String status = captured ? "captured" : "authorized";
                    respond(exchange, 200, mapper.writeValueAsBytes(Map.of(
                            "id", paymentId,
                            "order_id", providerOrderId,
                            "amount", amount,
                            "currency", order.currency(),
                            "status", status,
                            "captured", captured)));
                    return;
                }
                respond(exchange, 404, new byte[0]);
            } catch (Exception exception) {
                respond(exchange, 500, mapper.writeValueAsBytes(Map.of("error", "stub failure")));
            }
        }

        private void respond(HttpExchange exchange, int status, byte[] body) throws IOException {
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            try (var stream = exchange.getResponseBody()) {
                stream.write(body);
            }
        }

        @Override
        public void close() {
            server.stop(0);
        }

        private record ProviderOrder(long amount, String currency) {}
    }
}
