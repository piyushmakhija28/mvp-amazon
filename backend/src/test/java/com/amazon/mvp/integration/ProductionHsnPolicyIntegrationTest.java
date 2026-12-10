package com.amazon.mvp.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amazon.mvp.form.OrderCreateForm;
import com.amazon.mvp.form.ProductCreateForm;
import com.amazon.mvp.form.ProductUpdateForm;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MvcResult;

/** Verifies production HSN policy rejects incomplete catalog tax data before commerce state changes. */
@SpringBootTest(properties = "app.invoice.required-hsn-digits=6")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Production HSN policy integration tests")
class ProductionHsnPolicyIntegrationTest extends IntegrationTestSupport {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void restoreSeedHsn() {
        jdbcTemplate.update("UPDATE products SET hsn_code = NULL WHERE sku = 'ELC-1001'");
    }

    @Test
    @DisplayName("should reject checkout without required HSN before creating an order or changing stock")
    void shouldRejectCheckoutMissingRequiredHsnWithoutSideEffects() throws Exception {
        Long productId = findSeededProductIdBySku("ELC-1001");
        int originalStock = jdbcTemplate.queryForObject("SELECT stock_quantity FROM products WHERE id = ?", Integer.class, productId);
        long originalOrders = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM orders", Long.class);
        jdbcTemplate.update("UPDATE products SET hsn_code = NULL WHERE id = ?", productId);
        String token = signUpAndAuthenticate("missing-hsn-checkout");

        OrderCreateForm form = new OrderCreateForm();
        form.setShippingFullName("Test Buyer");
        form.setShippingPhone("+919876543210");
        form.setShippingLine1("Test Road");
        form.setShippingCity("Bengaluru");
        form.setShippingState("Karnataka");
        form.setShippingPostalCode("560038");
        form.setShippingCountry("India");
        OrderCreateForm.OrderItemForm item = new OrderCreateForm.OrderItemForm();
        item.setProductId(productId);
        item.setQuantity(1);
        form.setItems(List.of(item));

        mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isConflict());

        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM orders", Long.class)).isEqualTo(originalOrders);
        assertThat(jdbcTemplate.queryForObject("SELECT stock_quantity FROM products WHERE id = ?", Integer.class, productId))
                .isEqualTo(originalStock);
    }

    @Test
    @DisplayName("should reject an admin product HSN shorter than the configured seller minimum")
    void shouldRejectProductBelowConfiguredMinimum() throws Exception {
        String adminToken = loginAndVerify2fa("admin@amazonmvp.com", "Admin@123").getAccessToken();
        ProductCreateForm form = new ProductCreateForm();
        form.setSku("HSN-MIN-" + java.util.UUID.randomUUID().toString().substring(0, 8));
        form.setTitle("HSN minimum policy product");
        form.setDescription("Valid product with a short HSN");
        form.setPrice(new BigDecimal("100.00"));
        form.setMrp(new BigDecimal("100.00"));
        form.setGstRatePercent(new BigDecimal("18.00"));
        form.setHsnCode("8518");
        form.setStockQuantity(5);
        form.setCategoryId(1L);

        mockMvc.perform(post("/api/v1/admin/products")
                        .header("Authorization", bearerToken(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("should reject clearing HSN when seller policy requires a minimum and preserve the existing code")
    void shouldRejectClearingHsnRequiredBySellerPolicy() throws Exception {
        String adminToken = loginAndVerify2fa("admin@amazonmvp.com", "Admin@123").getAccessToken();
        ProductCreateForm create = new ProductCreateForm();
        create.setSku("HSN-CLEAR-POLICY-" + java.util.UUID.randomUUID().toString().substring(0, 8));
        create.setTitle("Policy protected HSN product");
        create.setDescription("The seller policy requires an HSN classification.");
        create.setPrice(new BigDecimal("100.00"));
        create.setMrp(new BigDecimal("100.00"));
        create.setHsnCode("85183000");
        create.setStockQuantity(1);
        create.setCategoryId(1L);

        MvcResult created = mockMvc.perform(post("/api/v1/admin/products")
                        .header("Authorization", bearerToken(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(create)))
                .andExpect(status().isCreated())
                .andReturn();
        Long productId = objectMapper.readTree(created.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        ProductUpdateForm clear = new ProductUpdateForm();
        clear.setHsnCode("");
        mockMvc.perform(put("/api/v1/admin/products/{productId}", productId)
                        .header("Authorization", bearerToken(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(clear)))
                .andExpect(status().isBadRequest());

        assertThat(jdbcTemplate.queryForObject("SELECT hsn_code FROM products WHERE id = ?", String.class, productId))
                .isEqualTo("85183000");
    }
}
