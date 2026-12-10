package com.amazon.mvp.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amazon.mvp.form.OrderCreateForm;
import com.amazon.mvp.form.CartAddForm;
import com.amazon.mvp.form.OrderStatusUpdateForm;
import com.amazon.mvp.form.PaymentInitiateForm;
import com.amazon.mvp.form.PaymentVerifyForm;
import com.amazon.mvp.form.ProductCreateForm;
import com.amazon.mvp.form.UserRoleUpdateForm;
import com.amazon.mvp.enums.OrderStatus;
import tools.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Exercises payment confirmation races against a real database transaction boundary.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Checkout concurrency integration tests")
class CheckoutConcurrencyIntegrationTest extends IntegrationTestSupport {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("should preserve both increments when two requests add to the same cart line concurrently")
    void shouldNotLoseConcurrentCartIncrements() throws Exception {
        Long productId = createProduct(10);
        String token = signUpAndAuthenticate("cart-increment-race");
        addCartQuantity(token, productId, 1).andExpect(status().isCreated());

        List<MvcResult> results = runAtSameTime(
                () -> addCartQuantity(token, productId, 1).andReturn(),
                () -> addCartQuantity(token, productId, 1).andReturn());

        assertThat(results).extracting(result -> result.getResponse().getStatus())
                .containsExactlyInAnyOrder(201, 201);
        mockMvc.perform(get("/api/v1/cart")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                        "$.data.items[0].quantity").value(3));
    }

    private org.springframework.test.web.servlet.ResultActions addCartQuantity(
            String token, Long productId, int quantity) throws Exception {
        CartAddForm form = new CartAddForm();
        form.setProductId(productId);
        form.setQuantity(quantity);
        return mockMvc.perform(post("/api/v1/cart/items")
                .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(form)));
    }

    /**
     * Competing paid orders for the final unit must not both decrement stock below zero.
     *
     * @throws Exception if a MockMvc request or concurrent worker fails
     */
    @Test
    @DisplayName("should allow only one competing payment to buy the last unit")
    void shouldPreventOversellAcrossCompetingPayments() throws Exception {
        Long productId = createProduct(1);
        String firstToken = signUpAndAuthenticate("oversell-race-a");
        String secondToken = signUpAndAuthenticate("oversell-race-b");
        List<MvcResult> results = runAtSameTime(
                () -> createOrderResult(firstToken, productId, 1),
                () -> createOrderResult(secondToken, productId, 1));

        assertThat(results).extracting(result -> result.getResponse().getStatus())
                .containsExactlyInAnyOrder(201, 409);
        MvcResult successfulOrder = results.stream()
                .filter(result -> result.getResponse().getStatus() == 201).findFirst().orElseThrow();
        Long orderId = objectMapper.readTree(successfulOrder.getResponse().getContentAsString())
                .path("data").path("id").asLong();
        mockMvc.perform(get("/api/v1/products/{productId}", productId))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                        "$.data.stockQuantity").value(1))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                        "$.data.reservedQuantity").value(1))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                        "$.data.availableStockQuantity").value(0));
        String winnerToken = successfulOrder == results.get(0) ? firstToken : secondToken;
        PaymentVerifyForm verification = initiateOnlinePayment(winnerToken, orderId);
        assertThat(verify(winnerToken, verification).getResponse().getStatus()).isEqualTo(200);
        mockMvc.perform(get("/api/v1/products/{productId}", productId))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                        "$.data.stockQuantity").value(0))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                        "$.data.reservedQuantity").value(0));
    }

    private MvcResult createOrderResult(String token, Long productId, int quantity) throws Exception {
        OrderCreateForm form = new OrderCreateForm();
        OrderCreateForm.OrderItemForm item = new OrderCreateForm.OrderItemForm();
        item.setProductId(productId);
        item.setQuantity(quantity);
        form.setShippingFullName("Aarav Sharma");
        form.setShippingPhone("+919876543210");
        form.setShippingLine1("42 Residency Road");
        form.setShippingCity("Bengaluru");
        form.setShippingState("Karnataka");
        form.setShippingPostalCode("560038");
        form.setShippingCountry("India");
        form.setItems(List.of(item));
        return mockMvc.perform(post("/api/v1/orders")
                .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(form))).andReturn();
    }

    /**
     * Repeated concurrent verification of one transaction must settle and decrement inventory once.
     *
     * @throws Exception if a MockMvc request or concurrent worker fails
     */
    @Test
    @DisplayName("should settle a concurrently double-submitted payment exactly once")
    void shouldProcessDuplicatePaymentVerificationOnce() throws Exception {
        Long productId = createProduct(3);
        String token = signUpAndAuthenticate("duplicate-payment-race");
        Long orderId = createOrder(token, productId, 1);
        PaymentVerifyForm verification = initiateOnlinePayment(token, orderId);

        List<MvcResult> results = runAtSameTime(
                () -> verify(token, verification),
                () -> verify(token, verification));

        assertThat(results).extracting(result -> result.getResponse().getStatus())
                .containsExactlyInAnyOrder(200, 409);
        mockMvc.perform(get("/api/v1/products/{productId}", productId))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                        "$.data.stockQuantity").value(2));
        assertReservationState(productId, orderId, "CONSUMED");
        mockMvc.perform(get("/api/v1/orders/{orderId}", orderId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                        "$.data.status").value("PAID"));
        mockMvc.perform(get("/api/v1/invoices/{orderId}", orderId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk());
    }

    /** Two simultaneous cancellations of the same paid order must restore stock only once. */
    @Test
    @DisplayName("should restore paid-order inventory exactly once for concurrent cancellations")
    void shouldRestoreInventoryOnceForConcurrentCancellations() throws Exception {
        Long productId = createProduct(3);
        String token = signUpAndAuthenticate("duplicate-cancel-race");
        Long orderId = createOrder(token, productId, 1);
        PaymentVerifyForm verification = initiateOnlinePayment(token, orderId);
        assertThat(verify(token, verification).getResponse().getStatus()).isEqualTo(200);

        List<MvcResult> results = runAtSameTime(
                () -> cancel(token, orderId),
                () -> cancel(token, orderId));

        assertThat(results).extracting(result -> result.getResponse().getStatus())
                .containsExactlyInAnyOrder(200, 409);
        mockMvc.perform(get("/api/v1/products/{productId}", productId))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                        "$.data.stockQuantity").value(3));
        mockMvc.perform(get("/api/v1/orders/{orderId}", orderId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                        "$.data.status").value("CANCELLED"));
        assertReservationState(productId, orderId, "RESTOCKED");
    }

    @Test
    @DisplayName("should invalidate pending payment when its order is cancelled")
    void shouldInvalidatePendingPaymentOnOrderCancellation() throws Exception {
        Long productId = createProduct(2);
        String token = signUpAndAuthenticate("cancel-pending-payment");
        Long orderId = createOrder(token, productId, 1);
        PaymentVerifyForm verification = initiateOnlinePayment(token, orderId);

        assertThat(cancel(token, orderId).getResponse().getStatus()).isEqualTo(200);
        assertThat(cancel(token, orderId).getResponse().getStatus()).isEqualTo(409);
        assertThat(verify(token, verification).getResponse().getStatus()).isEqualTo(409);

        mockMvc.perform(get("/api/v1/payments/{transactionId}", verification.getTransactionId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                        "$.data.status").value("FAILED"));
        assertReservationState(productId, orderId, "RELEASED");
        mockMvc.perform(get("/api/v1/products/{productId}", productId))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                        "$.data.stockQuantity").value(2));
    }

    @Test
    @DisplayName("should reject a new payment against a cancelled order")
    void shouldRejectPaymentInitiationForCancelledOrder() throws Exception {
        Long productId = createProduct(2);
        String token = signUpAndAuthenticate("initiate-cancelled-order");
        Long orderId = createOrder(token, productId, 1);
        assertThat(cancel(token, orderId).getResponse().getStatus()).isEqualTo(200);
        assertReservationState(productId, orderId, "RELEASED");

        PaymentInitiateForm form = new PaymentInitiateForm();
        form.setOrderId(orderId);
        form.setPaymentMethod(com.amazon.mvp.enums.PaymentMethod.CARD);
        form.setIdempotencyKey("cancelled-" + UUID.randomUUID());
        form.setCardLast4("4242");
        form.setCardNetwork("VISA");
        mockMvc.perform(post("/api/v1/payments/initiate")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("should invalidate pending payment when admin cancels its order")
    void shouldInvalidatePendingPaymentOnAdminCancellation() throws Exception {
        Long productId = createProduct(2);
        String token = signUpAndAuthenticate("admincancelpending");
        Long orderId = createOrder(token, productId, 1);
        PaymentVerifyForm verification = initiateOnlinePayment(token, orderId);
        String adminToken = loginAndVerify2fa("admin@amazonmvp.com", "Admin@123").getAccessToken();
        OrderStatusUpdateForm update = new OrderStatusUpdateForm();
        update.setStatus(OrderStatus.CANCELLED);
        update.setNote("Cancelled during payment review");

        mockMvc.perform(patch("/api/v1/admin/orders/{orderId}/status", orderId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isOk());
        assertThat(verify(token, verification).getResponse().getStatus()).isEqualTo(409);
        mockMvc.perform(get("/api/v1/payments/{transactionId}", verification.getTransactionId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                        "$.data.status").value("FAILED"));
        assertReservationState(productId, orderId, "RELEASED");
    }

    @Test
    @DisplayName("should serialize concurrent admin lockout attempts and preserve an enabled administrator")
    void shouldPreventConcurrentLastAdminLockout() throws Exception {
        List<java.util.Map<String, Object>> originalAdmins = jdbcTemplate.queryForList(
                "SELECT id, enabled FROM users WHERE role = 'ADMIN'");
        jdbcTemplate.update("UPDATE users SET role = 'CUSTOMER' WHERE role = 'ADMIN'");
        String emailA = uniqueEmail("admin-lockout-a");
        String emailB = uniqueEmail("admin-lockout-b");
        Long idA = null;
        Long idB = null;
        try {
            signUpCustomer("Admin Lockout A", emailA, DEFAULT_TEST_PASSWORD, null);
            signUpCustomer("Admin Lockout B", emailB, DEFAULT_TEST_PASSWORD, null);
            idA = jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, emailA);
            idB = jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, emailB);
            jdbcTemplate.update("UPDATE users SET role = 'ADMIN', enabled = TRUE WHERE id IN (?, ?)", idA, idB);
            String tokenA = loginAndVerify2fa(emailA, DEFAULT_TEST_PASSWORD).getAccessToken();
            String tokenB = loginAndVerify2fa(emailB, DEFAULT_TEST_PASSWORD).getAccessToken();
            Long firstAdminId = idA;
            Long secondAdminId = idB;

            UserRoleUpdateForm disable = UserRoleUpdateForm.builder().role(com.amazon.mvp.enums.Role.ADMIN)
                    .enabled(false).build();
            List<MvcResult> results = runAtSameTime(
                    () -> updateUserRole(tokenA, secondAdminId, disable),
                    () -> updateUserRole(tokenB, firstAdminId, disable));
            List<Integer> statuses = results.stream()
                    .map(result -> result.getResponse().getStatus())
                    .toList();
            // The losing admin may be rejected as unauthorized if the winning request disables that
            // account before its request authenticates; otherwise the service returns a conflict.
            assertThat(statuses).hasSize(2).contains(200);
            assertThat(statuses).allMatch(status -> status == 200 || status == 401 || status == 409);
            assertThat(statuses.stream().filter(status -> status != 200)).hasSize(1);
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM users WHERE role = 'ADMIN' AND enabled = TRUE", Integer.class))
                    .isEqualTo(1);
        } finally {
            if (idA != null && idB != null) {
                jdbcTemplate.update("UPDATE users SET role = 'CUSTOMER', enabled = TRUE WHERE id IN (?, ?)", idA, idB);
            }
            for (java.util.Map<String, Object> admin : originalAdmins) {
                jdbcTemplate.update("UPDATE users SET role = 'ADMIN', enabled = ? WHERE id = ?",
                        admin.get("enabled"), admin.get("id"));
            }
        }
    }

    private MvcResult updateUserRole(String token, Long userId, UserRoleUpdateForm form) throws Exception {
        return mockMvc.perform(patch("/api/v1/admin/users/{userId}/role", userId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andReturn();
    }

    @Test
    @DisplayName("should allow only one active payment challenge per order and bind idempotency details")
    void shouldAllowOnlyOneActivePaymentChallengePerOrder() throws Exception {
        Long productId = createProduct(2);
        String token = signUpAndAuthenticate("singleactivepayment");
        Long orderId = createOrder(token, productId, 1);
        String idempotencyKey = "single-" + UUID.randomUUID();
        PaymentInitiateForm first = cardPaymentForm(orderId, idempotencyKey);
        MvcResult initiated = mockMvc.perform(post("/api/v1/payments/initiate")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(first)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode payment = objectMapper.readTree(initiated.getResponse().getContentAsString()).path("data");

        PaymentInitiateForm second = cardPaymentForm(orderId, "another-" + UUID.randomUUID());
        mockMvc.perform(post("/api/v1/payments/initiate")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(second)))
                .andExpect(status().isConflict());

        PaymentInitiateForm changedRetry = new PaymentInitiateForm();
        changedRetry.setOrderId(orderId);
        changedRetry.setPaymentMethod(com.amazon.mvp.enums.PaymentMethod.COD);
        changedRetry.setIdempotencyKey(idempotencyKey);
        mockMvc.perform(post("/api/v1/payments/initiate")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(changedRetry)))
                .andExpect(status().isConflict());

        PaymentVerifyForm verification = new PaymentVerifyForm();
        verification.setTransactionId(payment.path("transactionId").asText());
        verification.setOtpCode(payment.path("devOtpHint").asText());
        verification.setSimulateOutcome("SUCCESS");
        assertThat(verify(token, verification).getResponse().getStatus()).isEqualTo(200);
        mockMvc.perform(get("/api/v1/products/{productId}", productId))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                        "$.data.stockQuantity").value(1));
    }

    private PaymentInitiateForm cardPaymentForm(Long orderId, String idempotencyKey) {
        PaymentInitiateForm form = new PaymentInitiateForm();
        form.setOrderId(orderId);
        form.setPaymentMethod(com.amazon.mvp.enums.PaymentMethod.CARD);
        form.setIdempotencyKey(idempotencyKey);
        form.setCardLast4("4242");
        form.setCardNetwork("VISA");
        return form;
    }

    private Long createProduct(int stock) throws Exception {
        String adminToken = loginAndVerify2fa("admin@amazonmvp.com", "Admin@123").getAccessToken();
        ProductCreateForm form = new ProductCreateForm();
        form.setSku("RACE-" + UUID.randomUUID().toString().substring(0, 12));
        form.setTitle("Concurrency Test Item");
        form.setBrand("Test Brand");
        form.setDescription("Product used for database concurrency verification");
        form.setPrice(new BigDecimal("100.00"));
        form.setMrp(new BigDecimal("120.00"));
        form.setStockQuantity(stock);
        form.setCategoryId(1L);
        form.setIsPrimeEligible(false);
        MvcResult result = mockMvc.perform(post("/api/v1/admin/products")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("id").asLong();
    }

    private Long createOrder(String token, Long productId, int quantity) throws Exception {
        OrderCreateForm.OrderItemForm item = new OrderCreateForm.OrderItemForm();
        item.setProductId(productId);
        item.setQuantity(quantity);
        OrderCreateForm order = new OrderCreateForm();
        order.setShippingFullName("Concurrency Buyer");
        order.setShippingPhone("919876543210");
        order.setShippingLine1("10 Test Street");
        order.setShippingCity("Bengaluru");
        order.setShippingState("Karnataka");
        order.setShippingPostalCode("560038");
        order.setShippingCountry("India");
        order.setItems(List.of(item));
        MvcResult result = mockMvc.perform(post("/api/v1/orders")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(order)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("id").asLong();
    }

    private PaymentVerifyForm initiateOnlinePayment(String token, Long orderId) throws Exception {
        PaymentInitiateForm form = new PaymentInitiateForm();
        form.setOrderId(orderId);
        form.setPaymentMethod(com.amazon.mvp.enums.PaymentMethod.CARD);
        form.setIdempotencyKey("race-" + UUID.randomUUID());
        form.setCardLast4("4242");
        form.setCardNetwork("VISA");
        MvcResult result = mockMvc.perform(post("/api/v1/payments/initiate")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode payment = objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
        PaymentVerifyForm verification = new PaymentVerifyForm();
        verification.setTransactionId(payment.path("transactionId").asText());
        verification.setOtpCode(payment.path("devOtpHint").asText());
        verification.setSimulateOutcome("SUCCESS");
        return verification;
    }

    private MvcResult verify(String token, PaymentVerifyForm form) throws Exception {
        return mockMvc.perform(post("/api/v1/payments/verify")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andReturn();
    }

    private MvcResult cancel(String token, Long orderId) throws Exception {
        return mockMvc.perform(post("/api/v1/orders/{orderId}/cancel", orderId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andReturn();
    }

    private void assertReservationState(Long productId, Long orderId, String expectedStatus) {
        assertThat(jdbcTemplate.queryForObject(
                "SELECT reserved_quantity FROM products WHERE id = ?", Integer.class, productId)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM inventory_reservations WHERE order_id = ? AND product_id = ?",
                String.class, orderId, productId)).isEqualTo(expectedStatus);
    }

    private List<MvcResult> runAtSameTime(Callable<MvcResult> first, Callable<MvcResult> second)
            throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<MvcResult> firstResult = executor.submit(awaitStart(first, ready, start));
            Future<MvcResult> secondResult = executor.submit(awaitStart(second, ready, start));
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            return List.of(firstResult.get(30, TimeUnit.SECONDS), secondResult.get(30, TimeUnit.SECONDS));
        } finally {
            start.countDown();
            executor.shutdownNow();
            assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }
    }

    private Callable<MvcResult> awaitStart(Callable<MvcResult> action, CountDownLatch ready, CountDownLatch start) {
        return () -> {
            ready.countDown();
            if (!start.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Concurrent test start barrier timed out");
            }
            return action.call();
        };
    }
}
