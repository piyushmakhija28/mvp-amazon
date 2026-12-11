package com.amazon.mvp.integration;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.InventoryAdjustmentReason;
import com.amazon.mvp.form.InventoryAdjustmentForm;
import com.amazon.mvp.form.ReviewCreateForm;
import com.amazon.mvp.form.ReviewModerationForm;
import com.amazon.mvp.repository.UserRepository;
import com.amazon.mvp.security.JwtService;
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
 * Full-stack integration tests for administrative inventory adjustment audit ledger and review moderation.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Inventory Audit and Review Moderation Integration Tests")
class InventoryAuditAndReviewModerationIntegrationTest extends IntegrationTestSupport {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtService jwtService;

    /**
     * Verifies role authorization, stock adjustment audit trail, negative stock rejection,
     * and review hiding/restoration with public rating recalculation.
     *
     * @throws Exception if MockMvc requests fail
     */
    @Test
    @DisplayName("should enforce admin authorization, record inventory audit ledger, and moderate reviews")
    void shouldManageInventoryAdjustmentsAndModerateReviews() throws Exception {
        String customerToken = signUpAndAuthenticate("ops-customer");
        Long productId = findSeededProductIdBySku("ELC-1001");

        mockMvc.perform(get("/api/v1/admin/inventory-adjustments")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/reviews")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken)))
                .andExpect(status().isForbidden());

        User admin = userRepository.findByEmailIgnoreCase("admin@amazonmvp.com")
                .orElseThrow(() -> new IllegalStateException("Seeded admin missing"));
        String adminToken = jwtService.generateAccessToken(admin);

        MvcResult productBeforeRes = mockMvc.perform(get("/api/v1/products/{productId}", productId))
                .andExpect(status().isOk())
                .andReturn();
        var productBefore = objectMapper.readTree(productBeforeRes.getResponse().getContentAsString()).path("data");
        int initialStock = productBefore.path("stockQuantity").asInt();
        int initialReviewCount = productBefore.path("reviewCount").asInt();

        InventoryAdjustmentForm restockForm = new InventoryAdjustmentForm();
        restockForm.setReasonCode(InventoryAdjustmentReason.RESTOCK);
        restockForm.setQuantityDelta(5);
        restockForm.setNote("Warehouse restock delivery");

        mockMvc.perform(post("/api/v1/admin/products/{productId}/inventory-adjustments", productId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(restockForm)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.previousQuantity").value(initialStock))
                .andExpect(jsonPath("$.data.newQuantity").value(initialStock + 5))
                .andExpect(jsonPath("$.data.reasonCode").value("RESTOCK"));

        InventoryAdjustmentForm underflowForm = new InventoryAdjustmentForm();
        underflowForm.setReasonCode(InventoryAdjustmentReason.SHRINKAGE);
        underflowForm.setQuantityDelta(-99999);
        mockMvc.perform(post("/api/v1/admin/products/{productId}/inventory-adjustments", productId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(underflowForm)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/admin/inventory-adjustments")
                        .param("productId", String.valueOf(productId))
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].note", hasItem("Warehouse restock delivery")));

        ReviewCreateForm reviewForm = new ReviewCreateForm();
        reviewForm.setRating(4);
        reviewForm.setTitle("Solid build");
        reviewForm.setComment("Battery life is dependable across a week.");
        MvcResult reviewRes = mockMvc.perform(post("/api/v1/products/{productId}/reviews", productId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reviewForm)))
                .andExpect(status().isCreated())
                .andReturn();
        long reviewId = objectMapper.readTree(reviewRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(get("/api/v1/products/{productId}/reviews", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].title", hasItem("Solid build")));

        ReviewModerationForm hideForm = new ReviewModerationForm();
        hideForm.setHidden(true);
        hideForm.setModerationReason("Off-topic promotional text");
        mockMvc.perform(patch("/api/v1/admin/reviews/{reviewId}/moderation", reviewId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(hideForm)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hidden").value(true))
                .andExpect(jsonPath("$.data.moderationReason").value("Off-topic promotional text"));

        mockMvc.perform(get("/api/v1/products/{productId}/reviews", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].title", not(hasItem("Solid build"))));

        mockMvc.perform(get("/api/v1/products/{productId}", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reviewCount").value(initialReviewCount));

        ReviewModerationForm restoreForm = new ReviewModerationForm();
        restoreForm.setHidden(false);
        mockMvc.perform(patch("/api/v1/admin/reviews/{reviewId}/moderation", reviewId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(restoreForm)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hidden").value(false));

        mockMvc.perform(get("/api/v1/products/{productId}/reviews", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].title", hasItem("Solid build")));
    }
}
