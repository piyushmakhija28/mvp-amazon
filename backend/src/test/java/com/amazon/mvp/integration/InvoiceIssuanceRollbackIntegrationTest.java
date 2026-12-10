package com.amazon.mvp.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amazon.mvp.form.CartAddForm;
import com.amazon.mvp.form.OrderCreateForm;
import com.amazon.mvp.form.OrderCreateForm.OrderItemForm;
import com.amazon.mvp.form.PaymentInitiateForm;
import com.amazon.mvp.enums.PaymentMethod;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MvcResult;

/** Verifies invoice persistence failure rolls the complete COD settlement transaction back. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Invoice issuance transaction rollback integration tests")
class InvoiceIssuanceRollbackIntegrationTest extends IntegrationTestSupport {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @DynamicPropertySource
    static void useInvalidSellerName(DynamicPropertyRegistry registry) {
        // The invoice header column is VARCHAR(150); forcing its write to fail exercises the real transaction boundary.
        registry.add("app.invoice.seller-name", () -> "S".repeat(151));
    }

    @Test
    @DisplayName("should roll back order status, stock, cart, payment, and invoice when invoice persistence fails")
    void shouldRollbackCodSettlementWhenInvoiceCannotBePersisted() throws Exception {
        String token = signUpAndAuthenticate("invoice-rollback");
        Long productId = findSeededProductIdBySku("ELC-1001");
        int stockBefore = jdbcTemplate.queryForObject(
                "SELECT stock_quantity FROM products WHERE id = ?", Integer.class, productId);

        CartAddForm cartForm = new CartAddForm();
        cartForm.setProductId(productId);
        cartForm.setQuantity(1);
        mockMvc.perform(post("/api/v1/cart/items")
                        .header("Authorization", bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cartForm)))
                .andExpect(status().isCreated());

        OrderItemForm item = new OrderItemForm();
        item.setProductId(productId);
        item.setQuantity(1);
        OrderCreateForm orderForm = new OrderCreateForm();
        orderForm.setShippingFullName("Rollback Buyer");
        orderForm.setShippingPhone("+919876543210");
        orderForm.setShippingLine1("Transaction Test Road");
        orderForm.setShippingCity("Bengaluru");
        orderForm.setShippingState("Karnataka");
        orderForm.setShippingPostalCode("560038");
        orderForm.setShippingCountry("India");
        orderForm.setItems(List.of(item));
        MvcResult orderResult = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderForm)))
                .andExpect(status().isCreated())
                .andReturn();
        long orderId = objectMapper.readTree(orderResult.getResponse().getContentAsString())
                .path("data").path("id").asLong();
        String orderNumber = objectMapper.readTree(orderResult.getResponse().getContentAsString())
                .path("data").path("orderNumber").asText();

        PaymentInitiateForm paymentForm = new PaymentInitiateForm();
        paymentForm.setOrderId(orderId);
        paymentForm.setPaymentMethod(PaymentMethod.COD);
        paymentForm.setIdempotencyKey("invoice-rollback-" + UUID.randomUUID());
        mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(paymentForm)))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/v1/orders/{orderId}", orderId)
                        .header("Authorization", bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                        "$.data.status").value("PAYMENT_PENDING"));
        mockMvc.perform(get("/api/v1/cart").header("Authorization", bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                        "$.data.items.length()").value(1));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT stock_quantity FROM products WHERE id = ?", Integer.class, productId)).isEqualTo(stockBefore);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoices WHERE order_id = ?", Long.class, orderId)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM payment_transactions WHERE order_id = ?", Long.class, orderId)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM orders WHERE id = ?", String.class, orderId)).isEqualTo("PAYMENT_PENDING");
        assertThat(orderNumber).isNotBlank();
    }
}
