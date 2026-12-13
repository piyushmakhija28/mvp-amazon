package com.amazon.mvp.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amazon.mvp.form.ReviewCreateForm;
import com.amazon.mvp.form.ReviewUpdateForm;
import com.amazon.mvp.form.ProductCreateForm;
import com.amazon.mvp.form.OrderCreateForm;
import com.amazon.mvp.form.OrderStatusUpdateForm;
import com.amazon.mvp.form.PaymentInitiateForm;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.repository.ReviewRepository;
import com.amazon.mvp.enums.OrderStatus;
import com.amazon.mvp.enums.PaymentMethod;
import tools.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Full-stack integration tests covering catalog search, filtering, sorting, pagination, product detail, and reviews.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Catalog and Review Integration Tests")
class CatalogAndReviewIntegrationTest extends IntegrationTestSupport {

    @Test
    void relatedProductsArePublicAndExcludeTheSource() throws Exception {
        Product source = productRepository.findBySkuIgnoreCase("ELC-1001").orElseThrow();
        mockMvc.perform(get("/api/v1/products/{id}/related", source.getId()).param("limit", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(lessThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data[*].id", org.hamcrest.Matchers.not(hasItem(source.getId().intValue()))));
        mockMvc.perform(get("/api/v1/products/{id}/related", Long.MAX_VALUE))
                .andExpect(status().isNotFound());
    }

    @Autowired
    private ReviewRepository reviewRepository;

    /**
     * Verifies keyword search returns matching seeded catalog products.
     *
     * @throws Exception if the MockMvc request fails
     */
    @Test
    @DisplayName("should search catalog products by keyword")
    void shouldSearchProductsByKeyword() throws Exception {
        mockMvc.perform(get("/api/v1/products")
                        .param("q", "Aurora"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data.content[*].sku", hasItem("ELC-1001")));
    }

    @Test
    @DisplayName("should treat LIKE wildcard characters literally and include descriptions in autocomplete")
    void shouldEscapeSearchWildcardsAndMatchDescriptionSuggestions() throws Exception {
        Product seed = productRepository.findBySkuIgnoreCase("ELC-1001").orElseThrow();
        String uniqueNeedle = "needle" + java.util.UUID.randomUUID().toString().replace("-", "");
        Product product = productRepository.save(Product.builder()
                .sku("SEARCH-" + java.util.UUID.randomUUID())
                .title("Special catalog item")
                .brand("LiteralBrand")
                .description("Needle phrase " + uniqueNeedle)
                .price(new BigDecimal("99.00"))
                .mrp(new BigDecimal("99.00"))
                .stockQuantity(3)
                .category(seed.getCategory())
                .active(true)
                .build());

        mockMvc.perform(get("/api/v1/products/suggest").param("q", uniqueNeedle))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].id").value(product.getId()));

        mockMvc.perform(get("/api/v1/products").param("q", "%" + uniqueNeedle))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(0)));
        mockMvc.perform(get("/api/v1/products").param("q", uniqueNeedle.substring(0, 10) + "_"
                        + uniqueNeedle.substring(10)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(0)));
    }

    @Test
    @DisplayName("should reject unsupported catalog sort keys")
    void shouldRejectUnsupportedSortKey() throws Exception {
        mockMvc.perform(get("/api/v1/products").param("sortBy", "lowestPriceMaybe"))
                .andExpect(status().isBadRequest());
    }

    /**
     * Verifies combined filtering by categorySlug, minPrice, maxPrice, and minRating.
     *
     * @throws Exception if the MockMvc request fails
     */
    @Test
    @DisplayName("should filter products by categorySlug, minPrice, maxPrice, and minRating")
    void shouldFilterProductsByCategoryPriceAndRating() throws Exception {
        mockMvc.perform(get("/api/v1/products")
                        .param("categorySlug", "electronics")
                        .param("minPrice", "2000")
                        .param("maxPrice", "6000")
                        .param("minRating", "4.4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data.content[*].categoryName", everyItem(org.hamcrest.Matchers.is("Electronics"))))
                .andExpect(jsonPath("$.data.content[*].price", everyItem(greaterThanOrEqualTo(2000.0))))
                .andExpect(jsonPath("$.data.content[*].price", everyItem(lessThanOrEqualTo(6000.0))))
                .andExpect(jsonPath("$.data.content[*].averageRating", everyItem(greaterThanOrEqualTo(4.4))));
    }

    @Test
    @DisplayName("should filter rounded discount percentages while preserving page totals and sort order")
    void shouldFilterByMinimumDiscountAndKeepPaginationConsistent() throws Exception {
        String brand = "DiscountFilter-" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Product seed = productRepository.findBySkuIgnoreCase("ELC-1001").orElseThrow();
        saveDiscountProduct(brand, seed, "DISCOUNT-" + java.util.UUID.randomUUID().toString().substring(0, 8),
                "100.00", "100.00");
        saveDiscountProduct(brand, seed, "DISCOUNT-" + java.util.UUID.randomUUID().toString().substring(0, 8),
                "70.00", "100.00");
        saveDiscountProduct(brand, seed, "DISCOUNT-" + java.util.UUID.randomUUID().toString().substring(0, 8),
                "69.50", "100.00");
        saveDiscountProduct(brand, seed, "DISCOUNT-" + java.util.UUID.randomUUID().toString().substring(0, 8),
                "69.00", "100.00");

        mockMvc.perform(get("/api/v1/products").param("brand", brand).param("minDiscountPercent", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pagination.totalElements").value(4));

        mockMvc.perform(get("/api/v1/products").param("brand", brand).param("minDiscountPercent", "30"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pagination.totalElements").value(3))
                .andExpect(jsonPath("$.data.content[*].discountPercent", everyItem(greaterThanOrEqualTo(30))));

        mockMvc.perform(get("/api/v1/products").param("brand", brand).param("minDiscountPercent", "31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pagination.totalElements").value(2));

        mockMvc.perform(get("/api/v1/products").param("brand", brand)
                        .param("minDiscountPercent", "31").param("maxPrice", "70")
                        .param("inStockOnly", "true").param("sortBy", "price_asc")
                        .param("page", "0").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pagination.totalElements").value(2))
                .andExpect(jsonPath("$.data.pagination.totalPages").value(2))
                .andExpect(jsonPath("$.data.content[0].price").value(69.0));

        mockMvc.perform(get("/api/v1/products").param("brand", brand).param("minDiscountPercent", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pagination.totalElements").value(0));
    }

    @Test
    @DisplayName("should reject minimum discount values outside the percentage range or non-integers")
    void shouldRejectInvalidDiscountFilter() throws Exception {
        for (String value : List.of("-1", "101", "30.5")) {
            mockMvc.perform(get("/api/v1/products").param("minDiscountPercent", value))
                    .andExpect(status().isBadRequest());
        }
    }

    private Product saveDiscountProduct(String brand, Product seed, String sku, String price, String mrp) {
        return productRepository.save(Product.builder()
                .sku(sku)
                .title("Discount test product " + sku)
                .brand(brand)
                .description("Integration fixture for discount filtering")
                .price(new BigDecimal(price))
                .mrp(new BigDecimal(mrp))
                .stockQuantity(10)
                .category(seed.getCategory())
                .active(true)
                .build());
    }

    /**
     * Verifies sorting by price_asc and rating_desc orders results as expected.
     *
     * @throws Exception if the MockMvc request fails
     */
    @Test
    @DisplayName("should sort products by price_asc and rating_desc")
    void shouldSortProductsByPriceAscAndRating() throws Exception {
        MvcResult priceAscResult = mockMvc.perform(get("/api/v1/products")
                        .param("sortBy", "price_asc")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode priceAscContent = objectMapper.readTree(priceAscResult.getResponse().getContentAsString())
                .path("data")
                .path("content");
        List<BigDecimal> prices = new ArrayList<>();
        for (JsonNode item : priceAscContent) {
            prices.add(item.path("price").decimalValue());
        }
        assertThat(prices).hasSizeGreaterThan(1);
        for (int i = 1; i < prices.size(); i++) {
            assertThat(prices.get(i)).isGreaterThanOrEqualTo(prices.get(i - 1));
        }

        MvcResult ratingResult = mockMvc.perform(get("/api/v1/products")
                        .param("sortBy", "rating_desc")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode ratingContent = objectMapper.readTree(ratingResult.getResponse().getContentAsString())
                .path("data")
                .path("content");
        List<Double> ratings = new ArrayList<>();
        for (JsonNode item : ratingContent) {
            ratings.add(item.path("averageRating").asDouble());
        }
        assertThat(ratings).hasSizeGreaterThan(1);
        for (int i = 1; i < ratings.size(); i++) {
            assertThat(ratings.get(i)).isLessThanOrEqualTo(ratings.get(i - 1));
        }
    }

    @Test
    @DisplayName("should clamp pagination inputs to the supported page and size boundaries")
    void shouldClampInvalidPaginationBounds() throws Exception {
        mockMvc.perform(get("/api/v1/products")
                        .param("page", "-4")
                        .param("size", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pagination.page").value(0))
                .andExpect(jsonPath("$.data.pagination.size").value(1));

        mockMvc.perform(get("/api/v1/products")
                        .param("page", "0")
                        .param("size", "10000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pagination.size").value(100));
    }

    @Test
    @DisplayName("should reject inverted catalog price bounds")
    void shouldRejectInvertedPriceBounds() throws Exception {
        mockMvc.perform(get("/api/v1/products")
                        .param("minPrice", "1000")
                        .param("maxPrice", "999"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("should reject invalid catalog filter ranges and oversized search input")
    void shouldRejectInvalidCatalogFilterValues() throws Exception {
        for (String[] filter : List.of(
                new String[]{"minPrice", "-0.01"},
                new String[]{"maxPrice", "-1"},
                new String[]{"minRating", "-0.1"},
                new String[]{"minRating", "5.1"},
                new String[]{"categoryId", "0"},
                new String[]{"q", "x".repeat(201)},
                new String[]{"brand", "x".repeat(101)})) {
            mockMvc.perform(get("/api/v1/products").param(filter[0], filter[1]))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false));
        }
        mockMvc.perform(get("/api/v1/products/suggest").param("q", "x".repeat(201)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/products")
                        .param("minPrice", "0")
                        .param("minRating", "0")
                        .param("categoryId", "1"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/products").param("minRating", "5"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("should reject review ratings outside one through five and blank titles")
    void shouldRejectInvalidReviewFields() throws Exception {
        String token = signUpAndAuthenticate("invalid-reviewer");
        Long productId = createProductForReviewLifecycle();
        List<ReviewCreateForm> invalidForms = new ArrayList<>();
        ReviewCreateForm missingRating = validReview();
        missingRating.setRating(null);
        invalidForms.add(missingRating);
        ReviewCreateForm lowRating = validReview();
        lowRating.setRating(0);
        invalidForms.add(lowRating);
        ReviewCreateForm highRating = validReview();
        highRating.setRating(6);
        invalidForms.add(highRating);
        ReviewCreateForm missingTitle = validReview();
        missingTitle.setTitle(null);
        invalidForms.add(missingTitle);
        ReviewCreateForm blankTitle = validReview();
        blankTitle.setTitle(" ");
        invalidForms.add(blankTitle);
        ReviewCreateForm longTitle = validReview();
        longTitle.setTitle("T".repeat(151));
        invalidForms.add(longTitle);
        ReviewCreateForm missingComment = validReview();
        missingComment.setComment(null);
        invalidForms.add(missingComment);
        ReviewCreateForm blankComment = validReview();
        blankComment.setComment(" ");
        invalidForms.add(blankComment);
        ReviewCreateForm longComment = validReview();
        longComment.setComment("C".repeat(2001));
        invalidForms.add(longComment);

        for (ReviewCreateForm invalid : invalidForms) {
            mockMvc.perform(post("/api/v1/products/{productId}/reviews", productId)
                            .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(invalid)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false));
        }
    }

    @Test
    @DisplayName("should accept review rating and text at their inclusive maximum lengths")
    void shouldAcceptReviewFieldBoundaries() throws Exception {
        String token = signUpAndAuthenticate("review-boundary");
        Long productId = findSeededProductIdBySku("ELC-1001");
        ReviewCreateForm boundary = validReview();
        boundary.setRating(1);
        boundary.setTitle("T".repeat(150));
        boundary.setComment("C".repeat(2000));

        mockMvc.perform(post("/api/v1/products/{productId}/reviews", productId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(boundary)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.rating").value(1))
                .andExpect(jsonPath("$.data.title").value("T".repeat(150)))
                .andExpect(jsonPath("$.data.comment").value("C".repeat(2000)));
    }

    @Test
    @DisplayName("should reject empty, blank, out-of-range, and oversized review updates")
    void shouldRejectInvalidReviewUpdates() throws Exception {
        String token = signUpAndAuthenticate("review-update-validation");
        Long productId = findSeededProductIdBySku("ELC-1002");
        ReviewCreateForm create = validReview();
        MvcResult created = mockMvc.perform(post("/api/v1/products/{productId}/reviews", productId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(create)))
                .andExpect(status().isCreated()).andReturn();
        long reviewId = objectMapper.readTree(created.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        List<ReviewUpdateForm> invalidForms = new ArrayList<>();
        invalidForms.add(new ReviewUpdateForm());
        ReviewUpdateForm blankUpdate = new ReviewUpdateForm();
        blankUpdate.setTitle(" ");
        invalidForms.add(blankUpdate);
        ReviewUpdateForm blankComment = new ReviewUpdateForm();
        blankComment.setComment("");
        invalidForms.add(blankComment);
        ReviewUpdateForm lowRating = new ReviewUpdateForm();
        lowRating.setRating(0);
        invalidForms.add(lowRating);
        ReviewUpdateForm highRating = new ReviewUpdateForm();
        highRating.setRating(6);
        invalidForms.add(highRating);
        ReviewUpdateForm longTitle = new ReviewUpdateForm();
        longTitle.setTitle("T".repeat(151));
        invalidForms.add(longTitle);
        ReviewUpdateForm longComment = new ReviewUpdateForm();
        longComment.setComment("C".repeat(2001));
        invalidForms.add(longComment);

        for (ReviewUpdateForm invalid : invalidForms) {
            mockMvc.perform(put("/api/v1/reviews/{reviewId}", reviewId)
                            .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(invalid)))
                    .andExpect(status().isBadRequest());
        }
    }

    private ReviewCreateForm validReview() {
        ReviewCreateForm form = new ReviewCreateForm();
        form.setRating(5);
        form.setTitle("Review title");
        form.setComment("A useful review comment.");
        return form;
    }

    /**
     * Verifies pagination metadata accurately reflects page number, size, totalElements, totalPages, and last flag.
     *
     * @throws Exception if the MockMvc request fails
     */
    @Test
    @DisplayName("should return accurate pagination metadata")
    void shouldReturnPaginationMetadata() throws Exception {
        mockMvc.perform(get("/api/v1/products")
                        .param("page", "0")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(5)))
                .andExpect(jsonPath("$.data.pagination.page").value(0))
                .andExpect(jsonPath("$.data.pagination.size").value(5))
                .andExpect(jsonPath("$.data.pagination.totalElements", greaterThanOrEqualTo(20)))
                .andExpect(jsonPath("$.data.pagination.totalPages", greaterThanOrEqualTo(4)))
                .andExpect(jsonPath("$.data.pagination.last").value(false));
    }

    /**
     * Verifies product detail endpoint returns complete product metadata and category info.
     *
     * @throws Exception if the MockMvc request fails
     */
    @Test
    @DisplayName("should fetch product detail by ID")
    void shouldFetchProductDetail() throws Exception {
        Long productId = findSeededProductIdBySku("ELC-1001");

        mockMvc.perform(get("/api/v1/products/{productId}", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(productId))
                .andExpect(jsonPath("$.data.sku").value("ELC-1001"))
                .andExpect(jsonPath("$.data.category.slug").value("electronics"))
                .andExpect(jsonPath("$.data.active").value(true));
    }

    /**
     * Verifies autocomplete suggestions and category listing return active catalog data.
     *
     * @throws Exception if a catalog request fails
     */
    @Test
    @DisplayName("should return product autocomplete suggestions and active categories")
    void shouldReturnSuggestionsAndCategories() throws Exception {
        mockMvc.perform(get("/api/v1/products/suggest").param("q", "Aurora"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data[0].sku").value("ELC-1001"));
        mockMvc.perform(get("/api/v1/products/suggest").param("q", " "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));
        mockMvc.perform(get("/api/v1/products/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(5))))
                .andExpect(jsonPath("$.data[?(@.slug == 'electronics')].productCount", hasSize(1)));
    }

    /**
     * Verifies an authenticated customer can submit a review and retrieve it from the product reviews endpoint.
     *
     * @throws Exception if any MockMvc request fails
     */
    @Test
    @DisplayName("should create product review when authenticated")
    void shouldCreateProductReview() throws Exception {
        String token = signUpAndAuthenticate("reviewer");
        Long productId = createProductForReviewLifecycle();
        JsonNode productBefore = objectMapper.readTree(mockMvc.perform(get("/api/v1/products/{productId}", productId))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        double baselineRating = productBefore.path("averageRating").asDouble();
        int baselineReviewCount = productBefore.path("reviewCount").asInt();

        ReviewCreateForm form = new ReviewCreateForm();
        form.setRating(5);
        form.setTitle("Crisp sound quality");
        form.setComment("Active noise cancellation works very well on flights.");

        MvcResult created = mockMvc.perform(post("/api/v1/products/{productId}/reviews", productId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.productId").value(productId))
                .andExpect(jsonPath("$.data.rating").value(5))
                .andExpect(jsonPath("$.data.verifiedPurchase").value(false))
                .andExpect(jsonPath("$.data.title").value("Crisp sound quality"))
                .andReturn();

        long reviewId = objectMapper.readTree(created.getResponse().getContentAsString())
                .path("data").path("id").asLong();
        ReviewUpdateForm updateForm = new ReviewUpdateForm();
        updateForm.setRating(3);
        updateForm.setTitle("Updated sound review");
        mockMvc.perform(put("/api/v1/reviews/{reviewId}", reviewId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateForm)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rating").value(3))
                .andExpect(jsonPath("$.data.title").value("Updated sound review"));

        mockMvc.perform(get("/api/v1/products/{productId}/reviews", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].title").value("Updated sound review"));

        mockMvc.perform(delete("/api/v1/reviews/{reviewId}", reviewId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk());
        MvcResult remainingReviews = mockMvc.perform(get("/api/v1/products/{productId}/reviews", productId)
                        .param("size", "100"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode remainingRows = objectMapper.readTree(remainingReviews.getResponse().getContentAsString())
                .path("data").path("content");
        for (JsonNode remainingReview : remainingRows) {
            assertThat(remainingReview.path("id").asLong()).isNotEqualTo(reviewId);
        }
        MvcResult afterDelete = mockMvc.perform(get("/api/v1/products/{productId}", productId))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode productAfter = objectMapper.readTree(afterDelete.getResponse().getContentAsString()).path("data");
        assertThat(productAfter.path("averageRating").asDouble()).isEqualTo(baselineRating);
        assertThat(productAfter.path("reviewCount").asInt()).isEqualTo(baselineReviewCount);
    }

    @Test
    @DisplayName("should reject another customer's review update and delete without changing persisted review state")
    void shouldEnforceReviewOwnershipThroughHttpAndDatabase() throws Exception {
        String ownerToken = signUpAndAuthenticate("review-owner");
        String otherCustomerToken = signUpAndAuthenticate("review-other-customer");
        Long productId = createProductForReviewLifecycle();
        ReviewCreateForm create = validReview();
        MvcResult created = mockMvc.perform(post("/api/v1/products/{productId}/reviews", productId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(create)))
                .andExpect(status().isCreated())
                .andReturn();
        long reviewId = objectMapper.readTree(created.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        ReviewUpdateForm unauthorizedUpdate = new ReviewUpdateForm();
        unauthorizedUpdate.setRating(1);
        unauthorizedUpdate.setTitle("Attempted takeover");
        mockMvc.perform(put("/api/v1/reviews/{reviewId}", reviewId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(otherCustomerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(unauthorizedUpdate)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/reviews/{reviewId}", reviewId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(otherCustomerToken)))
                .andExpect(status().isForbidden());

        var persisted = reviewRepository.findById(reviewId).orElseThrow();
        assertThat(persisted.getUser().getId()).isNotNull();
        assertThat(persisted.getRating()).isEqualTo(create.getRating());
        assertThat(persisted.getTitle()).isEqualTo(create.getTitle());

        String adminToken = loginAndVerify2fa("admin@amazonmvp.com", "Admin@123").getAccessToken();
        mockMvc.perform(delete("/api/v1/reviews/{reviewId}", reviewId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken)))
                .andExpect(status().isOk());
        assertThat(reviewRepository.findById(reviewId)).isEmpty();
    }

    @Test
    @DisplayName("should mark review verified when reviewer has a delivered order containing the product")
    void shouldMarkReviewVerifiedAfterDeliveredPurchase() throws Exception {
        Long productId = createProductForReviewLifecycle();
        String token = signUpAndAuthenticate("verified-reviewer");
        OrderCreateForm orderForm = new OrderCreateForm();
        orderForm.setShippingFullName("Verified Reviewer");
        orderForm.setShippingPhone("+919876543210");
        orderForm.setShippingLine1("42 Residency Road");
        orderForm.setShippingCity("Bengaluru");
        orderForm.setShippingState("Karnataka");
        orderForm.setShippingPostalCode("560038");
        OrderCreateForm.OrderItemForm orderItem = new OrderCreateForm.OrderItemForm();
        orderItem.setProductId(productId);
        orderItem.setQuantity(1);
        orderForm.setItems(List.of(orderItem));

        MvcResult createdOrder = mockMvc.perform(post("/api/v1/orders")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderForm)))
                .andExpect(status().isCreated())
                .andReturn();
        Long orderId = objectMapper.readTree(createdOrder.getResponse().getContentAsString())
                .path("data").path("id").asLong();
        PaymentInitiateForm payment = new PaymentInitiateForm();
        payment.setOrderId(orderId);
        payment.setPaymentMethod(PaymentMethod.COD);
        payment.setIdempotencyKey("verified-review-" + java.util.UUID.randomUUID());
        mockMvc.perform(post("/api/v1/payments/initiate")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payment)))
                .andExpect(status().isCreated());

        String adminToken = loginAndVerify2fa("admin@amazonmvp.com", "Admin@123").getAccessToken();
        for (OrderStatus next : List.of(OrderStatus.SHIPPED, OrderStatus.DELIVERED)) {
            OrderStatusUpdateForm update = new OrderStatusUpdateForm();
            update.setStatus(next);
            update.setNote("Review purchase verification fixture");
            mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                            .patch("/api/v1/admin/orders/{orderId}/status", orderId)
                            .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(update)))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(post("/api/v1/products/{productId}/reviews", productId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validReview())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.verifiedPurchase").value(true));
    }

    /**
     * Verifies fetching a non-existent product ID returns HTTP 404 Not Found.
     *
     * @throws Exception if the MockMvc request fails
     */
    @Test
    @DisplayName("should return 404 Not Found for non-existent product")
    void shouldReturnNotFoundForNonExistentProduct() throws Exception {
        mockMvc.perform(get("/api/v1/products/{productId}", 999999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(404));
    }

    private Long createProductForReviewLifecycle() throws Exception {
        String adminToken = loginAndVerify2fa("admin@amazonmvp.com", "Admin@123").getAccessToken();
        ProductCreateForm form = new ProductCreateForm();
        form.setSku("REVIEW-" + java.util.UUID.randomUUID().toString().substring(0, 12));
        form.setTitle("Review Lifecycle Product");
        form.setBrand("Review Test");
        form.setDescription("A dedicated product fixture for rating lifecycle checks.");
        form.setPrice(new BigDecimal("100.00"));
        form.setMrp(new BigDecimal("120.00"));
        form.setStockQuantity(3);
        form.setCategoryId(1L);
        MvcResult result = mockMvc.perform(post("/api/v1/admin/products")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data").path("id").asLong();
    }

    /**
     * Verifies submitting a second review for the same product by the same user fails with HTTP 409 Conflict.
     *
     * @throws Exception if any MockMvc request fails
     */
    @Test
    @DisplayName("should reject duplicate review by same user with 409 Conflict")
    void shouldRejectDuplicateReviewBySameUser() throws Exception {
        String token = signUpAndAuthenticate("dup-reviewer");
        Long productId = findSeededProductIdBySku("ELC-1002");

        ReviewCreateForm form = new ReviewCreateForm();
        form.setRating(4);
        form.setTitle("Great monitor");
        form.setComment("Sharp QHD display and reliable USB-C charging.");

        mockMvc.perform(post("/api/v1/products/{productId}/reviews", productId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/products/{productId}/reviews", productId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(409));
    }

    /**
     * Verifies unauthenticated review creation is rejected with HTTP 401 Unauthorized.
     *
     * @throws Exception if the MockMvc request fails
     */
    @Test
    @DisplayName("should reject unauthenticated review creation with 401 Unauthorized")
    void shouldRejectUnauthenticatedReviewCreation() throws Exception {
        Long productId = findSeededProductIdBySku("ELC-1001");

        ReviewCreateForm form = new ReviewCreateForm();
        form.setRating(5);
        form.setTitle("Unauthorized review");
        form.setComment("Should not be accepted without JWT token.");

        mockMvc.perform(post("/api/v1/products/{productId}/reviews", productId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(401));
    }
}
