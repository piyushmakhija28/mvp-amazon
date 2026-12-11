package com.amazon.mvp.integration;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.DiscountType;
import com.amazon.mvp.form.CategoryForm;
import com.amazon.mvp.form.CouponForm;
import com.amazon.mvp.form.OrderCreateForm;
import com.amazon.mvp.form.OrderQuoteForm;
import com.amazon.mvp.repository.UserRepository;
import com.amazon.mvp.security.JwtService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Full-stack integration tests for Admin Category CRUD and Server-Authoritative Coupon quote/redemption.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Category CRUD and Coupon Integration Tests")
class CategoryAndCouponIntegrationTest extends IntegrationTestSupport {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtService jwtService;

    /**
     * Verifies admin category CRUD lifecycle and active-category storefront filtering.
     *
     * @throws Exception if MockMvc requests fail
     */
    @Test
    @DisplayName("should create, update, list, and delete unused catalog categories")
    void shouldManageCategoriesEndToEnd() throws Exception {
        User admin = userRepository.findByEmailIgnoreCase("admin@amazonmvp.com")
                .orElseThrow(() -> new IllegalStateException("Seeded admin missing"));
        String adminToken = jwtService.generateAccessToken(admin);

        CategoryForm createForm = new CategoryForm();
        createForm.setName("Wearables");
        createForm.setDescription("Smartwatches and bands");
        createForm.setDisplayOrder(1);

        MvcResult createResult = mockMvc.perform(post("/api/v1/admin/categories")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createForm)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.slug").value("wearables"))
                .andReturn();
        long categoryId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(get("/api/v1/products/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].slug", hasItem("wearables")));

        CategoryForm updateForm = new CategoryForm();
        updateForm.setName("Smart Wearables");
        updateForm.setSlug("smart-wearables");
        updateForm.setDisplayOrder(2);
        mockMvc.perform(put("/api/v1/admin/categories/{id}", categoryId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateForm)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.slug").value("smart-wearables"));

        mockMvc.perform(delete("/api/v1/admin/categories/{id}", categoryId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/products/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].slug", not(hasItem("smart-wearables"))));
    }

    /**
     * Verifies coupon quote, atomic order redemption, usage-limit enforcement, and cancellation release.
     *
     * @throws Exception if MockMvc requests fail
     */
    @Test
    @DisplayName("should quote and redeem coupon atomically and release slot on order cancellation")
    void shouldQuoteRedeemAndReleaseCoupon() throws Exception {
        User admin = userRepository.findByEmailIgnoreCase("admin@amazonmvp.com")
                .orElseThrow(() -> new IllegalStateException("Seeded admin missing"));
        String adminToken = jwtService.generateAccessToken(admin);

        String couponCode = "PROMO20-" + System.nanoTime() % 10000;
        CouponForm couponForm = new CouponForm();
        couponForm.setCode(couponCode);
        couponForm.setDescription("20% off up to Rs. 500");
        couponForm.setDiscountType(DiscountType.PERCENTAGE);
        couponForm.setDiscountValue(new BigDecimal("20.00"));
        couponForm.setMaxDiscountAmount(new BigDecimal("500.00"));
        couponForm.setMinOrderSubtotal(new BigDecimal("1000.00"));
        couponForm.setUsageLimit(1);
        couponForm.setValidFrom(LocalDateTime.now().minusHours(1));
        couponForm.setValidUntil(LocalDateTime.now().plusDays(5));

        mockMvc.perform(post("/api/v1/admin/coupons")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(couponForm)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.code").value(couponCode));

        String customerToken = signUpAndAuthenticate("coupon-user");
        Long productId = findSeededProductIdBySku("ELC-1001");

        OrderCreateForm.OrderItemForm item = new OrderCreateForm.OrderItemForm();
        item.setProductId(productId);
        item.setQuantity(1);

        OrderQuoteForm quoteForm = new OrderQuoteForm();
        quoteForm.setItems(List.of(item));
        quoteForm.setCouponCode(couponCode);
        mockMvc.perform(post("/api/v1/orders/quote")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(quoteForm)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.couponCode").value(couponCode))
                .andExpect(jsonPath("$.data.discountAmount").value(500.00));

        OrderCreateForm orderForm = new OrderCreateForm();
        orderForm.setItems(List.of(item));
        orderForm.setCouponCode(couponCode);
        orderForm.setShippingFullName("Rohan Das");
        orderForm.setShippingPhone("+919876543210");
        orderForm.setShippingLine1("10 Park Street");
        orderForm.setShippingCity("Kolkata");
        orderForm.setShippingState("West Bengal");
        orderForm.setShippingPostalCode("700016");
        orderForm.setShippingCountry("India");

        MvcResult orderResult = mockMvc.perform(post("/api/v1/orders")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderForm)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.couponCode").value(couponCode))
                .andExpect(jsonPath("$.data.discountAmount").value(500.00))
                .andReturn();
        long orderId = objectMapper.readTree(orderResult.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/orders")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderForm)))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/v1/orders/{orderId}/cancel", orderId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/orders")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderForm)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.couponCode").value(couponCode));
    }
}
