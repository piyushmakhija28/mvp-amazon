package com.amazon.mvp.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.nullValue;

import com.amazon.mvp.form.LoginForm;
import com.amazon.mvp.form.OrderCreateForm;
import com.amazon.mvp.form.SignUpForm;
import com.amazon.mvp.form.VerifyOtpForm;
import com.amazon.mvp.repository.ProductRepository;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** HTTP-level contract, range validation, and authorization tests for admin analytics. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminDashboardAnalyticsIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private ProductRepository productRepository;

    @Test
    @DisplayName("returns unauthorized to anonymous users and forbidden to customers")
    void enforcesAdminAuthorization() throws Exception {
        mockMvc.perform(get("/api/v1/admin/dashboard/analytics")).andExpect(status().isUnauthorized());
        String customerToken = registerAndLoginCustomer();
        mockMvc.perform(get("/api/v1/admin/dashboard/analytics")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("rejects unsupported ranges and returns bounded series for supported ranges")
    void validatesRangeAndReturnsContract() throws Exception {
        String adminToken = login("admin@amazonmvp.com", "Admin@123");
        mockMvc.perform(get("/api/v1/admin/dashboard/analytics")
                        .header("Authorization", "Bearer " + adminToken).param("range", "90d"))
                .andExpect(status().isBadRequest());

        assertRange(adminToken, "7d", 7);
        assertRange(adminToken, "30d", 30);
        assertRange(adminToken, "12m", 12);
    }

    @Test
    @DisplayName("admin order summaries include customer display name and first item snapshot only")
    void includesCustomerAndPrimaryProductInAdminOrderSummary() throws Exception {
        String customerToken = registerAndLoginCustomer();
        Long productId = productRepository.findBySkuIgnoreCase("ELC-1001").orElseThrow().getId();
        OrderCreateForm.OrderItemForm item = new OrderCreateForm.OrderItemForm();
        item.setProductId(productId);
        item.setQuantity(1);
        OrderCreateForm orderForm = new OrderCreateForm();
        orderForm.setShippingFullName("Analytics Customer");
        orderForm.setShippingPhone("+919876543211");
        orderForm.setShippingLine1("10 MG Road");
        orderForm.setShippingCity("Bengaluru");
        orderForm.setShippingState("Karnataka");
        orderForm.setShippingPostalCode("560001");
        orderForm.setShippingCountry("India");
        orderForm.setItems(java.util.List.of(item));
        MvcResult created = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderForm)))
                .andExpect(status().isCreated()).andReturn();
        long orderId = objectMapper.readTree(created.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        String adminToken = login("admin@amazonmvp.com", "Admin@123");
        MvcResult listed = mockMvc.perform(get("/api/v1/admin/orders")
                        .header("Authorization", "Bearer " + adminToken).param("size", "100"))
                .andExpect(status().isOk()).andReturn();
        JsonNode orders = objectMapper.readTree(listed.getResponse().getContentAsString())
                .path("data").path("content");
        JsonNode summary = null;
        for (JsonNode row : orders) {
            if (row.path("id").asLong() == orderId) {
                summary = row;
                break;
            }
        }
        assertThat(summary).isNotNull();
        assertThat(summary.path("customerName").asText()).isEqualTo("Analytics Customer");
        assertThat(summary.path("primaryItemTitle").asText()).isEqualTo("Aurora ANC Wireless Over-Ear Headphones");
        assertThat(summary.path("primaryItemImageUrl").asText()).isNotBlank();
        assertThat(summary.has("customerEmail")).isFalse();
        assertThat(summary.has("customerPhone")).isFalse();

        mockMvc.perform(post("/api/v1/orders/{orderId}/cancel", orderId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk());
    }

    private void assertRange(String token, String range, int buckets) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/admin/dashboard/analytics")
                        .header("Authorization", "Bearer " + token).param("range", range))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.range").value(range))
                .andExpect(jsonPath("$.data.timezone").value("Asia/Kolkata"))
                .andExpect(jsonPath("$.data.conversionTrackingAvailable").value(false))
                .andExpect(jsonPath("$.data.conversionRatePercent").value(nullValue()))
                .andExpect(jsonPath("$.data.revenue.current").isNumber())
                .andExpect(jsonPath("$.data.orders.current").isNumber())
                .andExpect(jsonPath("$.data.activeCustomers.current").isNumber())
                .andExpect(jsonPath("$.data.orderStatuses").isArray())
                .andExpect(jsonPath("$.data.topProducts").isArray())
                .andReturn();
        JsonNode data = objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
        assertThat(data.path("series").size()).isEqualTo(buckets);
        assertThat(data.path("periodStart").asText().compareTo(data.path("periodEndExclusive").asText())).isNegative();
        assertThat(data.path("previousPeriodEndExclusive").asText()).isEqualTo(data.path("periodStart").asText());
        assertThat(data.path("previousPeriodStart").asText().compareTo(data.path("periodStart").asText())).isNegative();
    }

    private String registerAndLoginCustomer() throws Exception {
        String email = "analytics-customer-" + UUID.randomUUID() + "@example.com";
        SignUpForm signup = new SignUpForm();
        signup.setFullName("Analytics Customer");
        signup.setEmail(email);
        signup.setPassword("CustomerPass123!");
        signup.setDpdpConsent(true);
        signup.setPhone("+919876543210");
        mockMvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(signup)))
                .andExpect(status().isCreated());
        return login(email, "CustomerPass123!");
    }

    private String login(String email, String password) throws Exception {
        LoginForm login = new LoginForm();
        login.setEmail(email);
        login.setPassword(password);
        MvcResult challengeResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(login)))
                .andExpect(status().isOk()).andReturn();
        JsonNode challenge = objectMapper.readTree(challengeResult.getResponse().getContentAsString()).path("data");
        VerifyOtpForm verify = new VerifyOtpForm();
        verify.setChallengeId(challenge.path("challengeId").asText());
        verify.setOtpCode(challenge.path("devOtpHint").asText());
        MvcResult verified = mockMvc.perform(post("/api/v1/auth/verify-2fa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verify)))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(verified.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();
    }
}
