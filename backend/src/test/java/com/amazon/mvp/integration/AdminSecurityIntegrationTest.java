package com.amazon.mvp.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amazon.mvp.entity.Product;
import com.amazon.mvp.enums.OrderStatus;
import com.amazon.mvp.enums.PaymentMethod;
import com.amazon.mvp.enums.Role;
import com.amazon.mvp.form.LoginForm;
import com.amazon.mvp.form.OrderCreateForm;
import com.amazon.mvp.form.OrderStatusUpdateForm;
import com.amazon.mvp.form.PaymentInitiateForm;
import com.amazon.mvp.form.PaymentVerifyForm;
import com.amazon.mvp.form.ProductCreateForm;
import com.amazon.mvp.form.ProductUpdateForm;
import com.amazon.mvp.form.SignUpForm;
import com.amazon.mvp.form.UserRoleUpdateForm;
import com.amazon.mvp.form.VerifyOtpForm;
import com.amazon.mvp.repository.ProductRepository;
import com.amazon.mvp.repository.UserRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * End-to-end MockMvc integration tests covering administrator 2FA authentication,
 * dashboard KPIs, catalog CRUD, order fulfillment transitions, and RBAC enforcement.
 */
@SpringBootTest
@AutoConfigureMockMvc(print = org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint.NONE)
@ActiveProfiles("test")
@DisplayName("Admin & Security RBAC Integration Tests")
class AdminSecurityIntegrationTest {

    @Test
    void customerCannotExportOrders() throws Exception {
        String email = "synthetic-" + UUID.randomUUID() + "@example.test";
        String customerToken = registerAndLoginCustomer(email);
        mockMvc.perform(get("/api/v1/admin/orders/export").header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        var user = userRepository.findByEmailIgnoreCase(email).orElseThrow();
        user.setRole(Role.ADMIN);
        userRepository.saveAndFlush(user);
        mockMvc.perform(get("/api/v1/admin/orders/export")
                        .param("status", "PAID").header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .contentTypeCompatibleWith("text/csv"));
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * Verifies admin user listing, role changes, account disablement, and authorization refresh behavior.
     *
     * @throws Exception if a MockMvc request fails
     */
    @Test
    @DisplayName("should list users, update roles, and block a disabled user's existing JWT")
    void shouldManageUserRoleAndEnabledState() throws Exception {
        String email = "admin-user-" + UUID.randomUUID() + "@example.com";
        String customerToken = registerAndLoginCustomer(email);
        String adminToken = loginWith2fa("admin@amazonmvp.com", "Admin@123");

        MvcResult users = mockMvc.perform(get("/api/v1/admin/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("page", "0")
                        .param("size", "100"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode userRows = readJson(users).path("data").path("content");
        Long userId = null;
        for (JsonNode user : userRows) {
            if (email.equals(user.path("email").asText())) {
                userId = user.path("id").asLong();
                break;
            }
        }
        assertThat(userId).isNotNull();
        UserRoleUpdateForm promote = UserRoleUpdateForm.builder().role(Role.ADMIN).enabled(true).build();
        mockMvc.perform(patch("/api/v1/admin/users/{userId}/role", userId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(promote)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("ADMIN"));

        mockMvc.perform(get("/api/v1/admin/dashboard")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk());

        UserRoleUpdateForm demote = UserRoleUpdateForm.builder().role(Role.CUSTOMER).enabled(true).build();
        mockMvc.perform(patch("/api/v1/admin/users/{userId}/role", userId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(demote)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("CUSTOMER"));
        mockMvc.perform(get("/api/v1/admin/dashboard")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        UserRoleUpdateForm disable = UserRoleUpdateForm.builder().role(Role.CUSTOMER).enabled(false).build();
        mockMvc.perform(patch("/api/v1/admin/users/{userId}/role", userId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(disable)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(false));
        mockMvc.perform(get("/api/v1/cart")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isUnauthorized());

        UserRoleUpdateForm restore = UserRoleUpdateForm.builder().role(Role.CUSTOMER).enabled(true).build();
        mockMvc.perform(patch("/api/v1/admin/users/{userId}/role", userId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(restore)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("should prevent the current administrator from disabling or demoting themself")
    void shouldPreventCurrentAdminLockout() throws Exception {
        String adminToken = loginWith2fa("admin@amazonmvp.com", "Admin@123");
        Long adminId = userRepository.findByEmailIgnoreCase("admin@amazonmvp.com")
                .orElseThrow().getId();

        UserRoleUpdateForm demote = UserRoleUpdateForm.builder().role(Role.CUSTOMER).enabled(true).build();
        mockMvc.perform(patch("/api/v1/admin/users/{userId}/role", adminId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(demote)))
                .andExpect(status().isConflict());

        UserRoleUpdateForm disable = UserRoleUpdateForm.builder().role(Role.ADMIN).enabled(false).build();
        mockMvc.perform(patch("/api/v1/admin/users/{userId}/role", adminId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(disable)))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/v1/admin/dashboard")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    /**
     * Verifies the complete admin workflow: 2FA login, dashboard KPI retrieval, product creation,
     * product update, order fulfillment status progression, and product soft-deletion.
     *
     * @throws Exception if MockMvc execution fails
     */
    @Test
    @DisplayName("should authenticate admin via 2FA, manage catalog, transition order statuses, and soft-delete product")
    void shouldExecuteFullAdminWorkflowWith2fa() throws Exception {
        String adminToken = loginWith2fa("admin@amazonmvp.com", "Admin@123");

        mockMvc.perform(get("/api/v1/admin/dashboard")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalUsers").isNumber())
                .andExpect(jsonPath("$.data.totalProducts").isNumber());

        ProductCreateForm createForm = new ProductCreateForm();
        createForm.setSku("ADM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        createForm.setTitle("Admin Created Smart Speaker");
        createForm.setBrand("EchoTest");
        createForm.setDescription("Smart speaker created during admin integration test");
        createForm.setPrice(new BigDecimal("2999.00"));
        createForm.setMrp(new BigDecimal("3999.00"));
        createForm.setStockQuantity(20);
        createForm.setCategoryId(1L);
        createForm.setIsPrimeEligible(true);

        MvcResult createResult = mockMvc.perform(post("/api/v1/admin/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createForm)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.title").value("Admin Created Smart Speaker"))
                .andReturn();

        Long productId = readJson(createResult).path("data").path("id").asLong();

        ProductUpdateForm updateForm = new ProductUpdateForm();
        updateForm.setTitle("Admin Updated Smart Speaker Pro");
        updateForm.setPrice(new BigDecimal("3299.00"));
        updateForm.setStockQuantity(25);

        mockMvc.perform(put("/api/v1/admin/products/{productId}", productId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateForm)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Admin Updated Smart Speaker Pro"))
                .andExpect(jsonPath("$.data.price").value(3299.00))
                .andExpect(jsonPath("$.data.stockQuantity").value(25));

        String customerToken = registerAndLoginCustomer("cust-admin-flow-" + UUID.randomUUID() + "@example.com");
        Long orderId = createAndPayOrderAsCustomer(customerToken, productId);

        for (OrderStatus nextStatus : List.of(OrderStatus.CONFIRMED, OrderStatus.SHIPPED, OrderStatus.DELIVERED)) {
            OrderStatusUpdateForm statusForm = new OrderStatusUpdateForm();
            statusForm.setStatus(nextStatus);
            statusForm.setNote("Transitioning to " + nextStatus.name());

            mockMvc.perform(patch("/api/v1/admin/orders/{orderId}/status", orderId)
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(statusForm)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value(nextStatus.name()));
        }

        mockMvc.perform(delete("/api/v1/admin/products/{productId}", productId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        Product archived = productRepository.findById(productId).orElseThrow();
        assertThat(archived.isActive()).isFalse();

        MvcResult archivedListResult = mockMvc.perform(get("/api/v1/admin/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("active", "false")
                        .param("page", "0")
                        .param("size", "100"))
                .andExpect(status().isOk()).andReturn();
        JsonNode archivedProducts = readJson(archivedListResult).path("data").path("content");
        assertThat(archivedProducts.toString()).contains("\"id\":" + productId, "\"active\":false");

        ProductUpdateForm reactivate = new ProductUpdateForm();
        reactivate.setActive(true);
        mockMvc.perform(put("/api/v1/admin/products/{productId}", productId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reactivate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(true));

        MvcResult activeListResult = mockMvc.perform(get("/api/v1/admin/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("active", "true"))
                .andExpect(status().isOk()).andReturn();
        assertThat(readJson(activeListResult).path("data").path("content").toString())
                .contains("\"id\":" + productId, "\"active\":true");
    }

    @Test
    @DisplayName("should reject catalog pricing relationships and out-of-range GST updates")
    void shouldRejectInvalidProductPricingAndTax() throws Exception {
        String adminToken = loginWith2fa("admin@amazonmvp.com", "Admin@123");
        ProductCreateForm invalidCreate = new ProductCreateForm();
        invalidCreate.setSku("INVALID-PRICE-" + UUID.randomUUID().toString().substring(0, 8));
        invalidCreate.setTitle("Invalid priced product");
        invalidCreate.setDescription("A product whose MRP is below its selling price.");
        invalidCreate.setPrice(new BigDecimal("200.00"));
        invalidCreate.setMrp(new BigDecimal("199.99"));
        invalidCreate.setStockQuantity(1);
        invalidCreate.setCategoryId(1L);

        mockMvc.perform(post("/api/v1/admin/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidCreate)))
                .andExpect(status().isBadRequest());

        ProductUpdateForm invalidUpdate = new ProductUpdateForm();
        invalidUpdate.setGstRatePercent(new BigDecimal("100.01"));
        mockMvc.perform(put("/api/v1/admin/products/{productId}",
                        productRepository.findBySkuIgnoreCase("ELC-1001").orElseThrow().getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidUpdate)))
                .andExpect(status().isBadRequest());

        ProductUpdateForm priceOnlyAboveMrp = new ProductUpdateForm();
        priceOnlyAboveMrp.setPrice(new BigDecimal("999999.00"));
        mockMvc.perform(put("/api/v1/admin/products/{productId}",
                        productRepository.findBySkuIgnoreCase("ELC-1001").orElseThrow().getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(priceOnlyAboveMrp)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("should treat an empty optional HSN as absent on create and clear it on update")
    void shouldCreateWithoutHsnAndClearExistingHsn() throws Exception {
        String adminToken = loginWith2fa("admin@amazonmvp.com", "Admin@123");

        ProductCreateForm createWithHsn = new ProductCreateForm();
        createWithHsn.setSku("HSN-CLEAR-" + UUID.randomUUID().toString().substring(0, 8));
        createWithHsn.setTitle("HSN clear validation product");
        createWithHsn.setDescription("A product used to verify optional HSN create and clear semantics.");
        createWithHsn.setPrice(new BigDecimal("100.00"));
        createWithHsn.setMrp(new BigDecimal("100.00"));
        createWithHsn.setHsnCode("85183000");
        createWithHsn.setStockQuantity(1);
        createWithHsn.setCategoryId(1L);

        MvcResult created = mockMvc.perform(post("/api/v1/admin/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createWithHsn)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.hsnCode").value("85183000"))
                .andReturn();
        Long productId = readJson(created).path("data").path("id").asLong();

        ProductUpdateForm clearHsn = new ProductUpdateForm();
        clearHsn.setHsnCode("");
        mockMvc.perform(put("/api/v1/admin/products/{productId}", productId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(clearHsn)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hsnCode").doesNotExist());
        assertThat(productRepository.findById(productId).orElseThrow().getHsnCode()).isNull();

        ProductCreateForm createWithoutHsn = new ProductCreateForm();
        createWithoutHsn.setSku("HSN-EMPTY-" + UUID.randomUUID().toString().substring(0, 8));
        createWithoutHsn.setTitle("Empty optional HSN product");
        createWithoutHsn.setDescription("An empty optional HSN should be normalized to absent.");
        createWithoutHsn.setPrice(new BigDecimal("100.00"));
        createWithoutHsn.setMrp(new BigDecimal("100.00"));
        createWithoutHsn.setHsnCode("");
        createWithoutHsn.setStockQuantity(1);
        createWithoutHsn.setCategoryId(1L);

        MvcResult createdWithoutHsn = mockMvc.perform(post("/api/v1/admin/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createWithoutHsn)))
                .andExpect(status().isCreated())
                .andReturn();
        Long productWithoutHsnId = readJson(createdWithoutHsn).path("data").path("id").asLong();
        assertThat(productRepository.findById(productWithoutHsnId).orElseThrow().getHsnCode()).isNull();
    }

    @Test
    @DisplayName("should reject invalid nested catalog fields before writing products")
    void shouldRejectInvalidNestedCatalogFields() throws Exception {
        String adminToken = loginWith2fa("admin@amazonmvp.com", "Admin@123");
        ProductCreateForm valid = new ProductCreateForm();
        valid.setSku("VALIDATION-" + UUID.randomUUID().toString().substring(0, 8));
        valid.setTitle("Validation boundary product");
        valid.setDescription("A valid baseline request for testing nested field constraints.");
        valid.setPrice(new BigDecimal("10.00"));
        valid.setMrp(new BigDecimal("10.00"));
        valid.setStockQuantity(0);
        valid.setCategoryId(1L);

        for (String invalidGalleryUrl : List.of("", "x".repeat(501))) {
            ProductCreateForm invalid = objectMapper.convertValue(valid, ProductCreateForm.class);
            invalid.setGalleryUrls(List.of(invalidGalleryUrl));
            mockMvc.perform(post("/api/v1/admin/products")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(invalid)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false));
        }

        ProductCreateForm tooManyGalleryItems = objectMapper.convertValue(valid, ProductCreateForm.class);
        tooManyGalleryItems.setGalleryUrls(java.util.Collections.nCopies(21, "https://example.com/image.jpg"));
        mockMvc.perform(post("/api/v1/admin/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(tooManyGalleryItems)))
                .andExpect(status().isBadRequest());

        ProductCreateForm nullGalleryItem = objectMapper.convertValue(valid, ProductCreateForm.class);
        nullGalleryItem.setGalleryUrls(java.util.Collections.singletonList(null));
        mockMvc.perform(post("/api/v1/admin/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(nullGalleryItem)))
                .andExpect(status().isBadRequest());

        ProductCreateForm fractionalMoney = objectMapper.convertValue(valid, ProductCreateForm.class);
        fractionalMoney.setPrice(new BigDecimal("10.001"));
        fractionalMoney.setMrp(new BigDecimal("11.00"));
        mockMvc.perform(post("/api/v1/admin/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(fractionalMoney)))
                .andExpect(status().isBadRequest());

        ProductCreateForm nullGst = objectMapper.convertValue(valid, ProductCreateForm.class);
        nullGst.setGstRatePercent(null);
        mockMvc.perform(post("/api/v1/admin/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(nullGst)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("should accept product fields at their supported upper and lower boundaries")
    void shouldAcceptProductFieldBoundaries() throws Exception {
        String adminToken = loginWith2fa("admin@amazonmvp.com", "Admin@123");
        ProductCreateForm boundary = new ProductCreateForm();
        String uniqueSkuPrefix = "A" + UUID.randomUUID().toString().replace("-", "");
        boundary.setSku(uniqueSkuPrefix + "b".repeat(28) + "._-");
        boundary.setTitle("T".repeat(255));
        boundary.setBrand("B".repeat(100));
        boundary.setDescription("D".repeat(10_000));
        boundary.setPrice(new BigDecimal("0.01"));
        boundary.setMrp(new BigDecimal("0.01"));
        boundary.setGstRatePercent(new BigDecimal("0.00"));
        boundary.setHsnCode("85183000");
        boundary.setStockQuantity(0);
        boundary.setCategoryId(1L);
        boundary.setImageUrl("i".repeat(500));
        boundary.setGalleryUrls(java.util.Collections.nCopies(20, "g".repeat(500)));

        mockMvc.perform(post("/api/v1/admin/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(boundary)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.sku").value(boundary.getSku().toUpperCase()))
                .andExpect(jsonPath("$.data.gstRatePercent").value(0.00))
                .andExpect(jsonPath("$.data.stockQuantity").value(0));
    }

    @Test
    @DisplayName("should reject null required product fields and invalid SKU title or description boundaries")
    void shouldRejectInvalidCoreProductCreateFields() throws Exception {
        String adminToken = loginWith2fa("admin@amazonmvp.com", "Admin@123");
        ProductCreateForm valid = validProductCreateForm("CORE-" + UUID.randomUUID());

        for (String requiredField : List.of("sku", "title", "description", "price", "mrp",
                "gstRatePercent", "stockQuantity", "categoryId")) {
            tools.jackson.databind.node.ObjectNode request = (tools.jackson.databind.node.ObjectNode)
                    objectMapper.readTree(objectMapper.writeValueAsString(valid));
            request.putNull(requiredField);
            mockMvc.perform(post("/api/v1/admin/products")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest());
        }

        for (String invalidSku : List.of("starts with space", "bad/slash", "S".repeat(65))) {
            ProductCreateForm invalid = objectMapper.convertValue(valid, ProductCreateForm.class);
            invalid.setSku(invalidSku);
            assertProductCreateRejected(adminToken, invalid);
        }

        ProductCreateForm tooLongTitle = objectMapper.convertValue(valid, ProductCreateForm.class);
        tooLongTitle.setTitle("T".repeat(256));
        assertProductCreateRejected(adminToken, tooLongTitle);

        ProductCreateForm tooLongDescription = objectMapper.convertValue(valid, ProductCreateForm.class);
        tooLongDescription.setDescription("D".repeat(10_001));
        assertProductCreateRejected(adminToken, tooLongDescription);
    }

    @Test
    @DisplayName("should reject out of range or unrepresentable product money stock and category values")
    void shouldRejectInvalidProductNumericAndCategoryFields() throws Exception {
        String adminToken = loginWith2fa("admin@amazonmvp.com", "Admin@123");
        ProductCreateForm valid = validProductCreateForm("NUMERIC-" + UUID.randomUUID());

        for (BigDecimal price : List.of(new BigDecimal("0.00"), new BigDecimal("-0.01"),
                new BigDecimal("10.001"), new BigDecimal("10000000000.00"))) {
            ProductCreateForm invalid = objectMapper.convertValue(valid, ProductCreateForm.class);
            invalid.setPrice(price);
            invalid.setMrp(price.max(new BigDecimal("10.00")));
            assertProductCreateRejected(adminToken, invalid);
        }
        for (BigDecimal mrp : List.of(new BigDecimal("0.00"), new BigDecimal("-0.01"),
                new BigDecimal("10.001"), new BigDecimal("10000000000.00"))) {
            ProductCreateForm invalid = objectMapper.convertValue(valid, ProductCreateForm.class);
            invalid.setMrp(mrp);
            assertProductCreateRejected(adminToken, invalid);
        }
        for (BigDecimal gst : List.of(new BigDecimal("-0.01"), new BigDecimal("100.01"),
                new BigDecimal("100.001"))) {
            ProductCreateForm invalid = objectMapper.convertValue(valid, ProductCreateForm.class);
            invalid.setGstRatePercent(gst);
            assertProductCreateRejected(adminToken, invalid);
        }
        for (Integer stock : List.of(-1)) {
            ProductCreateForm invalid = objectMapper.convertValue(valid, ProductCreateForm.class);
            invalid.setStockQuantity(stock);
            assertProductCreateRejected(adminToken, invalid);
        }
        ProductCreateForm invalidCategory = objectMapper.convertValue(valid, ProductCreateForm.class);
        invalidCategory.setCategoryId(0L);
        assertProductCreateRejected(adminToken, invalidCategory);

        ProductCreateForm tooLongImage = objectMapper.convertValue(valid, ProductCreateForm.class);
        tooLongImage.setImageUrl("i".repeat(501));
        assertProductCreateRejected(adminToken, tooLongImage);
        ProductCreateForm tooLongBrand = objectMapper.convertValue(valid, ProductCreateForm.class);
        tooLongBrand.setBrand("b".repeat(101));
        assertProductCreateRejected(adminToken, tooLongBrand);
        ProductCreateForm tooLongHsn = objectMapper.convertValue(valid, ProductCreateForm.class);
        tooLongHsn.setHsnCode("h".repeat(17));
        assertProductCreateRejected(adminToken, tooLongHsn);
        for (String invalidHsn : List.of("ABCD", "123", "12345", "123456789", " 85183000 ")) {
            ProductCreateForm invalid = objectMapper.convertValue(valid, ProductCreateForm.class);
            invalid.setHsnCode(invalidHsn);
            assertProductCreateRejected(adminToken, invalid);
        }

        ProductCreateForm missingCategory = objectMapper.convertValue(valid, ProductCreateForm.class);
        missingCategory.setCategoryId(Long.MAX_VALUE);
        mockMvc.perform(post("/api/v1/admin/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(missingCategory)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("should accept GST endpoints and ignore null fields when another update field is supplied")
    void shouldAcceptGstBoundariesAndTreatNullUpdateFieldsAsUnchanged() throws Exception {
        String adminToken = loginWith2fa("admin@amazonmvp.com", "Admin@123");
        Long productId = productRepository.findBySkuIgnoreCase("ELC-1001").orElseThrow().getId();

        mockMvc.perform(put("/api/v1/admin/products/{productId}", productId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        ProductUpdateForm maxGst = new ProductUpdateForm();
        maxGst.setGstRatePercent(new BigDecimal("100.00"));
        mockMvc.perform(put("/api/v1/admin/products/{productId}", productId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(maxGst)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.gstRatePercent").value(100.00));

        ProductUpdateForm nulls = new ProductUpdateForm();
        nulls.setGstRatePercent(null);
        nulls.setPrice(null);
        nulls.setMrp(null);
        nulls.setActive(true);
        mockMvc.perform(put("/api/v1/admin/products/{productId}", productId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(nulls)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.gstRatePercent").value(100.00));
    }

    @Test
    @DisplayName("should reject out of range and overlength product update fields")
    void shouldRejectInvalidProductUpdateFields() throws Exception {
        String adminToken = loginWith2fa("admin@amazonmvp.com", "Admin@123");
        Long productId = productRepository.findBySkuIgnoreCase("ELC-1001").orElseThrow().getId();

        ProductUpdateForm valid = new ProductUpdateForm();
        valid.setTitle("Updated title");
        for (ProductUpdateForm invalid : List.of(
                updateWithTitle("T".repeat(256)),
                updateWithBrand("B".repeat(101)),
                updateWithDescription("D".repeat(10_001)),
                updateWithPrice(new BigDecimal("0.00")),
                updateWithPrice(new BigDecimal("10.001")),
                updateWithMrp(new BigDecimal("-0.01")),
                updateWithMrp(new BigDecimal("10000000000.00")),
                updateWithGst(new BigDecimal("-0.01")),
                updateWithGst(new BigDecimal("100.01")),
                updateWithStock(-1),
                updateWithCategory(0L),
                updateWithImage("i".repeat(501)),
                updateWithHsn("h".repeat(17)),
                updateWithHsn("ABCD"),
                updateWithHsn("12345"),
                updateWithHsn("123456789"),
                updateWithHsn("  "),
                updateWithGallery(List.of("")),
                updateWithGallery(List.of("g".repeat(501))),
                updateWithGallery(java.util.Collections.nCopies(21, "https://example.com/image.jpg")))) {
            mockMvc.perform(put("/api/v1/admin/products/{productId}", productId)
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(invalid)))
                    .andExpect(status().isBadRequest());
        }
        mockMvc.perform(put("/api/v1/admin/products/{productId}", productId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                updateWithGallery(java.util.Collections.singletonList(null)))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("should reject empty and whitespace-only product updates")
    void shouldRejectNoOpProductUpdates() throws Exception {
        String adminToken = loginWith2fa("admin@amazonmvp.com", "Admin@123");
        Long productId = productRepository.findBySkuIgnoreCase("ELC-1001").orElseThrow().getId();

        for (String body : List.of("{}", "{\"title\":\"   \"}", "{\"description\":\"\\t\\n\"}")) {
            mockMvc.perform(put("/api/v1/admin/products/{productId}", productId)
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    @DisplayName("should update clear and preserve product gallery URLs with patch-like null semantics")
    void shouldManageProductGalleryOnUpdate() throws Exception {
        String adminToken = loginWith2fa("admin@amazonmvp.com", "Admin@123");
        Long productId = productRepository.findBySkuIgnoreCase("ELC-1001").orElseThrow().getId();
        List<String> gallery = java.util.Collections.nCopies(20, "g".repeat(500));

        ProductUpdateForm setGallery = updateWithGallery(gallery);
        mockMvc.perform(put("/api/v1/admin/products/{productId}", productId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(setGallery)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.galleryUrls", hasSize(20)));

        ProductUpdateForm leaveGalleryUnchanged = new ProductUpdateForm();
        leaveGalleryUnchanged.setGalleryUrls(null);
        leaveGalleryUnchanged.setActive(true);
        mockMvc.perform(put("/api/v1/admin/products/{productId}", productId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(leaveGalleryUnchanged)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.galleryUrls", hasSize(20)));

        mockMvc.perform(put("/api/v1/admin/products/{productId}", productId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"galleryUrls\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.galleryUrls", hasSize(0)));
    }

    @Test
    @DisplayName("should require a payment flow before an admin can mark a pending order paid or confirmed")
    void shouldPreventAdminFromBypassingPaymentForPendingOrders() throws Exception {
        String adminToken = loginWith2fa("admin@amazonmvp.com", "Admin@123");
        String customerToken = registerAndLoginCustomer("pending-admin-status-" + UUID.randomUUID() + "@example.com");
        Long productId = productRepository.findBySkuIgnoreCase("ELC-1001").orElseThrow().getId();
        OrderCreateForm.OrderItemForm item = new OrderCreateForm.OrderItemForm();
        item.setProductId(productId);
        item.setQuantity(1);
        OrderCreateForm orderForm = new OrderCreateForm();
        orderForm.setShippingFullName("Admin Status Customer");
        orderForm.setShippingPhone("919876543210");
        orderForm.setShippingLine1("1 Test Road");
        orderForm.setShippingCity("Bengaluru");
        orderForm.setShippingState("Karnataka");
        orderForm.setShippingPostalCode("560038");
        orderForm.setShippingCountry("India");
        orderForm.setItems(List.of(item));
        MvcResult created = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderForm)))
                .andExpect(status().isCreated())
                .andReturn();
        long orderId = objectMapper.readTree(created.getResponse().getContentAsString())
                .path("data").path("id").asLong();
        int stockBefore = productRepository.findById(productId).orElseThrow().getStockQuantity();

        for (OrderStatus status : List.of(OrderStatus.PAID, OrderStatus.CONFIRMED)) {
            OrderStatusUpdateForm update = new OrderStatusUpdateForm();
            update.setStatus(status);
            mockMvc.perform(patch("/api/v1/admin/orders/{orderId}/status", orderId)
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(update)))
                    .andExpect(status().isConflict());
        }
        mockMvc.perform(get("/api/v1/orders/{orderId}", orderId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAYMENT_PENDING"));
        assertThat(productRepository.findById(productId).orElseThrow().getStockQuantity()).isEqualTo(stockBefore);
    }

    @Test
    @DisplayName("should reject admin stock reductions below quantities reserved by pending orders")
    void shouldProtectReservedInventoryFromAdminStockReduction() throws Exception {
        String adminToken = loginWith2fa("admin@amazonmvp.com", "Admin@123");
        String customerToken = registerAndLoginCustomer("reserved-stock-admin-" + UUID.randomUUID() + "@example.com");
        Long productId = productRepository.findBySkuIgnoreCase("ELC-1001").orElseThrow().getId();
        OrderCreateForm.OrderItemForm item = new OrderCreateForm.OrderItemForm();
        item.setProductId(productId);
        item.setQuantity(2);
        OrderCreateForm orderForm = new OrderCreateForm();
        orderForm.setShippingFullName("Reserved Stock Customer");
        orderForm.setShippingPhone("919876543210");
        orderForm.setShippingLine1("1 Reservation Road");
        orderForm.setShippingCity("Bengaluru");
        orderForm.setShippingState("Karnataka");
        orderForm.setShippingPostalCode("560038");
        orderForm.setShippingCountry("India");
        orderForm.setItems(List.of(item));
        MvcResult created = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderForm)))
                .andExpect(status().isCreated()).andReturn();
        long orderId = readJson(created).path("data").path("id").asLong();
        int stockBefore = jdbcTemplate.queryForObject(
                "SELECT stock_quantity FROM products WHERE id = ?", Integer.class, productId);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT reserved_quantity FROM products WHERE id = ?", Integer.class, productId)).isEqualTo(2);

        ProductUpdateForm invalidReduction = new ProductUpdateForm();
        invalidReduction.setStockQuantity(1);
        mockMvc.perform(put("/api/v1/admin/products/{productId}", productId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidReduction)))
                .andExpect(status().isConflict());

        assertThat(jdbcTemplate.queryForObject(
                "SELECT stock_quantity FROM products WHERE id = ?", Integer.class, productId)).isEqualTo(stockBefore);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT reserved_quantity FROM products WHERE id = ?", Integer.class, productId)).isEqualTo(2);
        mockMvc.perform(post("/api/v1/orders/{orderId}/cancel", orderId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("should reject invalid order status and user role enum values")
    void shouldRejectUnknownAdminEnumValues() throws Exception {
        String adminToken = loginWith2fa("admin@amazonmvp.com", "Admin@123");

        mockMvc.perform(patch("/api/v1/admin/orders/{orderId}/status", 1L)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"UNKNOWN_STATUS\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/v1/admin/users/{userId}/role", 1L)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"SUPERUSER\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("should calculate dashboard KPIs from committed checkout, cancellation, refund, and disabled-user state")
    void shouldCalculateDashboardKpisFromCommerceLifecycle() throws Exception {
        String adminToken = loginWith2fa("admin@amazonmvp.com", "Admin@123");
        JsonNode baseline = readJson(mockMvc.perform(get("/api/v1/admin/dashboard")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andReturn()).path("data");
        BigDecimal baselineRevenue = baseline.path("totalRevenue").decimalValue();

        String customerEmail = "dashboard-kpi-" + UUID.randomUUID() + "@example.com";
        String customerToken = registerAndLoginCustomer(customerEmail);
        ProductCreateForm productForm = validProductCreateForm("DASH-" + UUID.randomUUID().toString()
                .substring(0, 8).toUpperCase());
        productForm.setPrice(new BigDecimal("100.00"));
        productForm.setMrp(new BigDecimal("100.00"));
        productForm.setStockQuantity(5);
        MvcResult productResult = mockMvc.perform(post("/api/v1/admin/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(productForm)))
                .andExpect(status().isCreated()).andReturn();
        Long productId = readJson(productResult).path("data").path("id").asLong();

        OrderCreateForm.OrderItemForm line = new OrderCreateForm.OrderItemForm();
        line.setProductId(productId);
        line.setQuantity(1);
        OrderCreateForm orderForm = new OrderCreateForm();
        orderForm.setShippingFullName("Dashboard Customer");
        orderForm.setShippingPhone("919876543210");
        orderForm.setShippingLine1("1 KPI Road");
        orderForm.setShippingCity("Bengaluru");
        orderForm.setShippingState("Karnataka");
        orderForm.setShippingPostalCode("560001");
        orderForm.setShippingCountry("India");
        orderForm.setItems(List.of(line));
        MvcResult orderResult = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderForm)))
                .andExpect(status().isCreated()).andReturn();
        JsonNode order = readJson(orderResult).path("data");
        Long orderId = order.path("id").asLong();
        BigDecimal orderTotal = order.path("grandTotal").decimalValue();

        JsonNode pending = dashboard(adminToken);
        assertThat(pending.path("totalOrders").asLong()).isEqualTo(baseline.path("totalOrders").asLong() + 1);
        assertThat(pending.path("pendingOrders").asLong()).isEqualTo(baseline.path("pendingOrders").asLong() + 1);
        assertThat(pending.path("totalProducts").asLong()).isEqualTo(baseline.path("totalProducts").asLong() + 1);
        assertThat(pending.path("lowStockProducts").asLong())
                .isEqualTo(baseline.path("lowStockProducts").asLong() + 1);
        assertThat(pending.path("lowStockProductList").size()).isLessThanOrEqualTo(10);
        JsonNode lowStockProduct = null;
        for (JsonNode candidate : pending.path("lowStockProductList")) {
            if (candidate.path("id").asLong() == productId) {
                lowStockProduct = candidate;
                break;
            }
        }
        assertThat(lowStockProduct).isNotNull();
        assertThat(lowStockProduct.path("availableStockQuantity").asInt()).isEqualTo(4);
        assertThat(pending.path("totalUsers").asLong()).isEqualTo(baseline.path("totalUsers").asLong() + 1);
        assertThat(pending.path("totalRevenue").decimalValue()).isEqualByComparingTo(baselineRevenue);

        PaymentInitiateForm initiate = new PaymentInitiateForm();
        initiate.setOrderId(orderId);
        initiate.setPaymentMethod(PaymentMethod.UPI);
        initiate.setIdempotencyKey("dashboard-kpi-" + UUID.randomUUID());
        initiate.setUpiId("dashboard@okaxis");
        MvcResult initiated = mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(initiate)))
                .andExpect(status().isCreated()).andReturn();
        JsonNode payment = readJson(initiated).path("data");
        PaymentVerifyForm verify = new PaymentVerifyForm();
        verify.setTransactionId(payment.path("transactionId").asText());
        verify.setOtpCode(payment.path("devOtpHint").asText());
        mockMvc.perform(post("/api/v1/payments/verify")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verify)))
                .andExpect(status().isOk());

        JsonNode paid = dashboard(adminToken);
        assertThat(paid.path("pendingOrders").asLong()).isEqualTo(baseline.path("pendingOrders").asLong() + 1);
        assertThat(paid.path("totalRevenue").decimalValue())
                .isEqualByComparingTo(baselineRevenue.add(orderTotal));

        mockMvc.perform(post("/api/v1/orders/{orderId}/cancel", orderId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk());
        Long customerId = userRepository.findByEmailIgnoreCase(customerEmail).orElseThrow().getId();
        UserRoleUpdateForm disableCustomer = UserRoleUpdateForm.builder().role(Role.CUSTOMER).enabled(false).build();
        mockMvc.perform(patch("/api/v1/admin/users/{userId}/role", customerId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(disableCustomer)))
                .andExpect(status().isOk());

        JsonNode cancelled = dashboard(adminToken);
        assertThat(cancelled.path("totalOrders").asLong()).isEqualTo(baseline.path("totalOrders").asLong() + 1);
        assertThat(cancelled.path("pendingOrders").asLong()).isEqualTo(baseline.path("pendingOrders").asLong());
        assertThat(cancelled.path("totalRevenue").decimalValue()).isEqualByComparingTo(baselineRevenue);
        assertThat(cancelled.path("totalUsers").asLong()).isEqualTo(baseline.path("totalUsers").asLong() + 1);
    }

    private JsonNode dashboard(String adminToken) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/admin/dashboard")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andReturn();
        return readJson(result).path("data");
    }

    private ProductCreateForm validProductCreateForm(String sku) {
        ProductCreateForm form = new ProductCreateForm();
        form.setSku(sku);
        form.setTitle("Valid product");
        form.setDescription("Valid product description");
        form.setPrice(new BigDecimal("10.00"));
        form.setMrp(new BigDecimal("10.00"));
        form.setGstRatePercent(new BigDecimal("18.00"));
        form.setHsnCode("85183000");
        form.setStockQuantity(1);
        form.setCategoryId(1L);
        return form;
    }

    private void assertProductCreateRejected(String adminToken, ProductCreateForm form) throws Exception {
        mockMvc.perform(post("/api/v1/admin/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isBadRequest());
    }

    private ProductUpdateForm updateWithTitle(String value) {
        ProductUpdateForm form = new ProductUpdateForm();
        form.setTitle(value);
        return form;
    }

    private ProductUpdateForm updateWithBrand(String value) {
        ProductUpdateForm form = new ProductUpdateForm();
        form.setBrand(value);
        return form;
    }

    private ProductUpdateForm updateWithDescription(String value) {
        ProductUpdateForm form = new ProductUpdateForm();
        form.setDescription(value);
        return form;
    }

    private ProductUpdateForm updateWithPrice(BigDecimal value) {
        ProductUpdateForm form = new ProductUpdateForm();
        form.setPrice(value);
        return form;
    }

    private ProductUpdateForm updateWithMrp(BigDecimal value) {
        ProductUpdateForm form = new ProductUpdateForm();
        form.setMrp(value);
        return form;
    }

    private ProductUpdateForm updateWithGst(BigDecimal value) {
        ProductUpdateForm form = new ProductUpdateForm();
        form.setGstRatePercent(value);
        return form;
    }

    private ProductUpdateForm updateWithStock(Integer value) {
        ProductUpdateForm form = new ProductUpdateForm();
        form.setStockQuantity(value);
        return form;
    }

    private ProductUpdateForm updateWithCategory(Long value) {
        ProductUpdateForm form = new ProductUpdateForm();
        form.setCategoryId(value);
        return form;
    }

    private ProductUpdateForm updateWithImage(String value) {
        ProductUpdateForm form = new ProductUpdateForm();
        form.setImageUrl(value);
        return form;
    }

    private ProductUpdateForm updateWithHsn(String value) {
        ProductUpdateForm form = new ProductUpdateForm();
        form.setHsnCode(value);
        return form;
    }

    private ProductUpdateForm updateWithGallery(List<String> value) {
        ProductUpdateForm form = new ProductUpdateForm();
        form.setGalleryUrls(value);
        return form;
    }

    /**
     * Verifies that an authenticated CUSTOMER receives HTTP 403 Forbidden on all admin endpoints.
     *
     * @throws Exception if MockMvc execution fails
     */
    @Test
    @DisplayName("should return 403 Forbidden when CUSTOMER calls admin endpoints")
    void shouldReturn403WhenCustomerCallsAdminEndpoints() throws Exception {
        String customerToken = registerAndLoginCustomer("cust-rbac-" + UUID.randomUUID() + "@example.com");

        mockMvc.perform(get("/api/v1/admin/dashboard")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        ProductCreateForm createForm = new ProductCreateForm();
        createForm.setSku("UNAUTH-SKU-1");
        createForm.setTitle("Blocked Product");
        createForm.setDescription("Should not be created by customer");
        createForm.setPrice(new BigDecimal("100.00"));
        createForm.setMrp(new BigDecimal("120.00"));
        createForm.setStockQuantity(5);
        createForm.setCategoryId(1L);

        mockMvc.perform(post("/api/v1/admin/products")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createForm)))
                .andExpect(status().isForbidden());

        OrderStatusUpdateForm statusForm = new OrderStatusUpdateForm();
        statusForm.setStatus(OrderStatus.SHIPPED);

        mockMvc.perform(patch("/api/v1/admin/orders/{orderId}/status", 1L)
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(statusForm)))
                .andExpect(status().isForbidden());
    }

    /**
     * Verifies that unauthenticated requests to protected admin and customer endpoints return HTTP 401 Unauthorized.
     *
     * @throws Exception if MockMvc execution fails
     */
    @Test
    @DisplayName("should return 401 Unauthorized when unauthenticated requests hit protected endpoints")
    void shouldReturn401WhenUnauthenticated() throws Exception {
        mockMvc.perform(get("/api/v1/admin/dashboard"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(patch("/api/v1/admin/orders/{orderId}/status", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/orders"))
                .andExpect(status().isUnauthorized());
    }

    /**
     * Creates an order and completes UPI payment verification as a customer to reach PAID status.
     *
     * @param customerToken authenticated customer JWT
     * @param productId     target product identifier
     * @return created order identifier in PAID status
     * @throws Exception if order or payment requests fail
     */
    private Long createAndPayOrderAsCustomer(String customerToken, Long productId) throws Exception {
        OrderCreateForm.OrderItemForm item = new OrderCreateForm.OrderItemForm();
        item.setProductId(productId);
        item.setQuantity(1);

        OrderCreateForm orderForm = new OrderCreateForm();
        orderForm.setShippingFullName("Rohan Verma");
        orderForm.setShippingPhone("+919876543211");
        orderForm.setShippingLine1("10 MG Road");
        orderForm.setShippingCity("Bengaluru");
        orderForm.setShippingState("Karnataka");
        orderForm.setShippingPostalCode("560001");
        orderForm.setShippingCountry("India");
        orderForm.setItems(List.of(item));

        MvcResult orderResult = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderForm)))
                .andExpect(status().isCreated())
                .andReturn();
        Long orderId = readJson(orderResult).path("data").path("id").asLong();

        PaymentInitiateForm initForm = new PaymentInitiateForm();
        initForm.setOrderId(orderId);
        initForm.setPaymentMethod(PaymentMethod.UPI);
        initForm.setIdempotencyKey("adm-flow-" + UUID.randomUUID());
        initForm.setUpiId("rohan@okhdfcbank");

        MvcResult initResult = mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(initForm)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode paymentData = readJson(initResult).path("data");
        PaymentVerifyForm verifyForm = new PaymentVerifyForm();
        verifyForm.setTransactionId(paymentData.path("transactionId").asText());
        verifyForm.setOtpCode(paymentData.path("devOtpHint").asText());
        verifyForm.setSimulateOutcome("SUCCESS");

        mockMvc.perform(post("/api/v1/payments/verify")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyForm)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUCCEEDED"));

        return orderId;
    }

    /**
     * Registers a new customer account and completes 2FA login to obtain a bearer token.
     *
     * @param email unique customer email
     * @return JWT access token
     * @throws Exception if registration or login fails
     */
    private String registerAndLoginCustomer(String email) throws Exception {
        SignUpForm signUpForm = new SignUpForm();
        signUpForm.setFullName("RBAC Customer");
        signUpForm.setEmail(email);
        signUpForm.setPassword("CustomerPass123!");
        signUpForm.setDpdpConsent(true);
        signUpForm.setPhone("+919876543210");

        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(signUpForm)))
                .andExpect(status().isCreated());

        return loginWith2fa(email, "CustomerPass123!");
    }

    /**
     * Authenticates credentials and completes 2FA OTP verification to return a JWT access token.
     *
     * @param email    account email
     * @param password account raw password
     * @return JWT access token
     * @throws Exception if login or 2FA verification fails
     */
    private String loginWith2fa(String email, String password) throws Exception {
        LoginForm loginForm = new LoginForm();
        loginForm.setEmail(email);
        loginForm.setPassword(password);

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginForm)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.requires2fa").value(true))
                .andReturn();

        JsonNode challenge = readJson(loginResult).path("data");
        VerifyOtpForm otpForm = new VerifyOtpForm();
        otpForm.setChallengeId(challenge.path("challengeId").asText());
        otpForm.setOtpCode(challenge.path("devOtpHint").asText());

        MvcResult verifyResult = mockMvc.perform(post("/api/v1/auth/verify-2fa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(otpForm)))
                .andExpect(status().isOk())
                .andReturn();

        return readJson(verifyResult).path("data").path("accessToken").asText();
    }

    /**
     * Parses the JSON response body of a MockMvc result into a Jackson tree.
     *
     * @param result executed MockMvc result
     * @return root JsonNode
     * @throws Exception if JSON parsing fails
     */
    private JsonNode readJson(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}
