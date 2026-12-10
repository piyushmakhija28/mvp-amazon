package com.amazon.mvp.integration;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amazon.mvp.form.AddressCreateForm;
import com.amazon.mvp.form.AddressUpdateForm;
import com.amazon.mvp.form.CartAddForm;
import com.amazon.mvp.form.CartMergeForm;
import com.amazon.mvp.form.CartMergeItemForm;
import com.amazon.mvp.form.CartUpdateForm;
import com.amazon.mvp.form.ProductCreateForm;
import com.amazon.mvp.form.WishlistItemCreateForm;
import tools.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Full-stack integration tests covering shopping cart, wishlist move-to-cart, and address book CRUD/IDOR protection.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Cart, Wishlist, and Address Integration Tests")
class CartWishlistAddressIntegrationTest extends IntegrationTestSupport {

    @Test
    @DisplayName("exposes simulated payment mode without requiring authentication")
    void shouldExposeSimulatedPaymentMode() throws Exception {
        mockMvc.perform(get("/api/v1/payments/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.razorpayEnabled").value(false));
    }

    /**
     * Verifies adding items to cart, updating item quantity, removing a single item, and clearing the cart.
     *
     * @throws Exception if any MockMvc request fails
     */
    @Test
    @DisplayName("should add, update, remove, and clear cart items")
    void shouldManageCartLifecycle() throws Exception {
        String token = signUpAndAuthenticate("cart-user");
        Long firstProductId = findSeededProductIdBySku("ELC-1001");
        Long secondProductId = findSeededProductIdBySku("BOK-4001");
        int firstProductAvailableStock = productRepository.findById(firstProductId)
                .orElseThrow().getAvailableStockQuantity();

        CartAddForm addFirst = new CartAddForm();
        addFirst.setProductId(firstProductId);
        addFirst.setQuantity(2);

        MvcResult addResult = mockMvc.perform(post("/api/v1/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(addFirst)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.totalItems").value(2))
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].availableStockQuantity").value(firstProductAvailableStock))
                .andExpect(jsonPath("$.data.items[0].inStock").value(true))
                .andReturn();

        Long firstItemId = objectMapper.readTree(addResult.getResponse().getContentAsString())
                .path("data")
                .path("items")
                .get(0)
                .path("id")
                .asLong();

        CartAddForm addSecond = new CartAddForm();
        addSecond.setProductId(secondProductId);
        addSecond.setQuantity(1);

        mockMvc.perform(post("/api/v1/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(addSecond)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.totalItems").value(3))
                .andExpect(jsonPath("$.data.items", hasSize(2)));

        CartUpdateForm updateForm = new CartUpdateForm();
        updateForm.setQuantity(4);

        mockMvc.perform(put("/api/v1/cart/items/{itemId}", firstItemId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateForm)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalItems").value(5));

        mockMvc.perform(delete("/api/v1/cart/items/{itemId}", firstItemId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalItems").value(1))
                .andExpect(jsonPath("$.data.items", hasSize(1)));

        mockMvc.perform(delete("/api/v1/cart")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/v1/cart")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalItems").value(0))
                .andExpect(jsonPath("$.data.subtotal").value(0.0))
                .andExpect(jsonPath("$.data.estimatedGst").value(0.0))
                .andExpect(jsonPath("$.data.deliveryFee").value(0.0))
                .andExpect(jsonPath("$.data.grandTotal").value(0.0))
                .andExpect(jsonPath("$.data.items", hasSize(0)));
    }

    /**
     * Verifies adding a product to the wishlist and moving it to the cart clears the wishlist and populates the cart.
     *
     * @throws Exception if any MockMvc request fails
     */
    @Test
    @DisplayName("should add product to wishlist and move it to cart")
    void shouldAddToWishlistAndMoveToCart() throws Exception {
        String token = signUpAndAuthenticate("wishlist-user");
        Long productId = findSeededProductIdBySku("ELC-1003");

        WishlistItemCreateForm form = new WishlistItemCreateForm();
        form.setProductId(productId);

        mockMvc.perform(post("/api/v1/wishlist")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.product.id").value(productId));

        mockMvc.perform(post("/api/v1/wishlist/{productId}/move-to-cart", productId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalItems").value(1))
                .andExpect(jsonPath("$.data.items[0].productId").value(productId));

        mockMvc.perform(get("/api/v1/wishlist")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));

        mockMvc.perform(get("/api/v1/cart")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalItems").value(1))
                .andExpect(jsonPath("$.data.items[0].productId").value(productId));
    }

    /**
     * Verifies guest cart duplicates merge with signed-in quantities, stock caps, and the 20-item limit.
     *
     * @throws Exception if a MockMvc request fails
     */
    @Test
    @DisplayName("should merge guest cart duplicates without exceeding stock or per-product quantity limit")
    void shouldMergeGuestCartWithDuplicateLinesAndQuantityCaps() throws Exception {
        String token = signUpAndAuthenticate("guest-cart-merge");
        Long cappedProductId = findSeededProductIdBySku("ELC-1001");
        Long duplicateProductId = findSeededProductIdBySku("BOK-4001");
        Long stockLimitedProductId = findSeededProductIdBySku("HMK-3003");

        CartAddForm existingLine = new CartAddForm();
        existingLine.setProductId(cappedProductId);
        existingLine.setQuantity(18);
        mockMvc.perform(post("/api/v1/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(existingLine)))
                .andExpect(status().isCreated());

        CartMergeItemForm cappedLineA = mergeItem(cappedProductId, 2);
        CartMergeItemForm cappedLineB = mergeItem(cappedProductId, 5);
        CartMergeItemForm duplicateLineA = mergeItem(duplicateProductId, 3);
        CartMergeItemForm duplicateLineB = mergeItem(duplicateProductId, 2);
        CartMergeItemForm stockLimitedLine = mergeItem(stockLimitedProductId, 20);
        CartMergeForm merge = new CartMergeForm();
        merge.setMergeId(UUID.randomUUID().toString());
        merge.setItems(java.util.List.of(
                cappedLineA, cappedLineB, duplicateLineA, duplicateLineB, stockLimitedLine));

        mockMvc.perform(post("/api/v1/cart/merge")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(merge)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(3)))
                .andExpect(jsonPath("$.data.items[0].productId").value(cappedProductId))
                .andExpect(jsonPath("$.data.items[0].quantity").value(20))
                .andExpect(jsonPath("$.data.items[1].productId").value(duplicateProductId))
                .andExpect(jsonPath("$.data.items[1].quantity").value(5))
                .andExpect(jsonPath("$.data.items[2].productId").value(stockLimitedProductId))
                .andExpect(jsonPath("$.data.items[2].quantity").value(14))
                .andExpect(jsonPath("$.data.totalItems").value(39));

        // A retry after a lost response reuses the same key and must not increment any line again.
        mockMvc.perform(post("/api/v1/cart/merge")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(merge)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalItems").value(39));

        // Idempotency keys are scoped to the authenticated owner; another buyer can merge the same key.
        String otherBuyerToken = signUpAndAuthenticate("guest-cart-merge-other-user");
        CartMergeForm otherBuyerMerge = new CartMergeForm();
        otherBuyerMerge.setMergeId(merge.getMergeId());
        otherBuyerMerge.setItems(java.util.List.of(mergeItem(duplicateProductId, 1)));
        mockMvc.perform(post("/api/v1/cart/merge")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(otherBuyerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(otherBuyerMerge)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.totalItems").value(1));
    }

    /** Verifies nested guest-cart line validation rejects missing IDs and quantities outside 1..20. */
    @Test
    @DisplayName("should reject invalid nested guest cart lines before merging")
    void shouldRejectInvalidGuestCartMergeLines() throws Exception {
        String token = signUpAndAuthenticate("invalid-guest-cart-merge");
        Long productId = findSeededProductIdBySku("ELC-1001");

        CartMergeForm missingProduct = new CartMergeForm();
        missingProduct.setItems(java.util.List.of(mergeItem(null, 1)));
        assertInvalidMerge(token, missingProduct);

        CartMergeForm zeroProduct = new CartMergeForm();
        zeroProduct.setItems(java.util.List.of(mergeItem(0L, 1)));
        assertInvalidMerge(token, zeroProduct);

        CartMergeForm negativeProduct = new CartMergeForm();
        negativeProduct.setItems(java.util.List.of(mergeItem(-1L, 1)));
        assertInvalidMerge(token, negativeProduct);

        CartMergeForm belowMinimum = new CartMergeForm();
        belowMinimum.setItems(java.util.List.of(mergeItem(productId, 0)));
        assertInvalidMerge(token, belowMinimum);

        CartMergeForm aboveMaximum = new CartMergeForm();
        aboveMaximum.setItems(java.util.List.of(mergeItem(productId, 21)));
        assertInvalidMerge(token, aboveMaximum);

        CartMergeForm negativeQuantity = new CartMergeForm();
        negativeQuantity.setItems(java.util.List.of(mergeItem(productId, -1)));
        assertInvalidMerge(token, negativeQuantity);

        CartMergeItemForm missingQuantityLine = mergeItem(productId, 1);
        missingQuantityLine.setQuantity(null);
        CartMergeForm missingQuantity = new CartMergeForm();
        missingQuantity.setItems(java.util.List.of(missingQuantityLine));
        assertInvalidMerge(token, missingQuantity);

        CartMergeForm nullItem = new CartMergeForm();
        nullItem.setItems(java.util.Collections.singletonList(null));
        assertInvalidMerge(token, nullItem);

        CartMergeForm invalidMergeId = new CartMergeForm();
        invalidMergeId.setMergeId("not-a-uuid");
        invalidMergeId.setItems(java.util.List.of(mergeItem(productId, 1)));
        assertInvalidMerge(token, invalidMergeId);

        mockMvc.perform(get("/api/v1/cart")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(0)));
    }

    private void assertInvalidMerge(String token, CartMergeForm form) throws Exception {
        mockMvc.perform(post("/api/v1/cart/merge")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("should accept inclusive cart quantity boundaries")
    void shouldAcceptCartQuantityMinimumAndMaximum() throws Exception {
        String token = signUpAndAuthenticate("cart-quantity-boundaries");
        Long productId = findSeededProductIdBySku("ELC-1001");

        CartAddForm addMaximum = new CartAddForm();
        addMaximum.setProductId(productId);
        addMaximum.setQuantity(20);
        MvcResult added = mockMvc.perform(post("/api/v1/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(addMaximum)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.items[0].quantity").value(20))
                .andReturn();
        long cartItemId = objectMapper.readTree(added.getResponse().getContentAsString())
                .path("data").path("items").get(0).path("id").asLong();

        CartUpdateForm updateMinimum = new CartUpdateForm();
        updateMinimum.setQuantity(1);
        mockMvc.perform(put("/api/v1/cart/items/{itemId}", cartItemId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateMinimum)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].quantity").value(1));
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 21})
    @DisplayName("should reject cart add quantities below one or above twenty")
    void shouldRejectCartAddQuantityOutsideInclusiveBounds(int quantity) throws Exception {
        String token = signUpAndAuthenticate("invalid-cart-add-quantity");
        CartAddForm form = new CartAddForm();
        form.setProductId(findSeededProductIdBySku("ELC-1001"));
        form.setQuantity(quantity);

        mockMvc.perform(post("/api/v1/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 21})
    @DisplayName("should reject cart update quantities below one or above twenty")
    void shouldRejectCartUpdateQuantityOutsideInclusiveBounds(int quantity) throws Exception {
        String token = signUpAndAuthenticate("cart-update-bound");
        CartAddForm add = new CartAddForm();
        add.setProductId(findSeededProductIdBySku("ELC-1001"));
        add.setQuantity(1);
        MvcResult added = mockMvc.perform(post("/api/v1/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(add)))
                .andExpect(status().isCreated())
                .andReturn();
        long cartItemId = objectMapper.readTree(added.getResponse().getContentAsString())
                .path("data").path("items").get(0).path("id").asLong();

        CartUpdateForm invalid = new CartUpdateForm();
        invalid.setQuantity(quantity);
        mockMvc.perform(put("/api/v1/cart/items/{itemId}", cartItemId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("should reject missing and nonpositive cart and wishlist product IDs")
    void shouldRejectMissingAndNonpositiveProductIds() throws Exception {
        String token = signUpAndAuthenticate("invalid-product-identifiers");
        for (Long productId : java.util.Arrays.asList(null, 0L, -1L)) {
            CartAddForm cartForm = new CartAddForm();
            cartForm.setProductId(productId);
            cartForm.setQuantity(1);
            mockMvc.perform(post("/api/v1/cart/items")
                            .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(cartForm)))
                    .andExpect(status().isBadRequest());

            WishlistItemCreateForm wishlistForm = new WishlistItemCreateForm();
            wishlistForm.setProductId(productId);
            mockMvc.perform(post("/api/v1/wishlist")
                            .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(wishlistForm)))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    @DisplayName("should reject null quantities on cart add and update requests")
    void shouldRejectNullCartQuantities() throws Exception {
        String token = signUpAndAuthenticate("null-cart-quantity");
        Long productId = findSeededProductIdBySku("ELC-1001");
        CartAddForm invalidAdd = new CartAddForm();
        invalidAdd.setProductId(productId);
        mockMvc.perform(post("/api/v1/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidAdd)))
                .andExpect(status().isBadRequest());

        CartAddForm validAdd = new CartAddForm();
        validAdd.setProductId(productId);
        validAdd.setQuantity(1);
        MvcResult added = mockMvc.perform(post("/api/v1/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validAdd)))
                .andExpect(status().isCreated())
                .andReturn();
        long cartItemId = objectMapper.readTree(added.getResponse().getContentAsString())
                .path("data").path("items").get(0).path("id").asLong();

        CartUpdateForm invalidUpdate = new CartUpdateForm();
        mockMvc.perform(put("/api/v1/cart/items/{itemId}", cartItemId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidUpdate)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/cart")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].quantity").value(1));
    }

    @Test
    @DisplayName("should reject empty, missing, and oversized guest cart collections")
    void shouldRejectGuestCartCollectionOutsideInclusiveBounds() throws Exception {
        String token = signUpAndAuthenticate("invalid-cart-collection");
        CartMergeForm missing = new CartMergeForm();
        assertInvalidMerge(token, missing);

        CartMergeForm empty = new CartMergeForm();
        empty.setItems(java.util.List.of());
        assertInvalidMerge(token, empty);

        CartMergeItemForm line = mergeItem(findSeededProductIdBySku("ELC-1001"), 1);
        CartMergeForm tooMany = new CartMergeForm();
        tooMany.setItems(java.util.Collections.nCopies(101, line));
        assertInvalidMerge(token, tooMany);

        CartMergeForm maximumAllowed = new CartMergeForm();
        maximumAllowed.setItems(java.util.Collections.nCopies(100, line));
        mockMvc.perform(post("/api/v1/cart/merge")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(maximumAllowed)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].quantity").value(20));
    }

    /**
     * Verifies save-for-later moves the cart row once and repeated saves do not duplicate the wishlist entry.
     *
     * @throws Exception if a MockMvc request fails
     */
    @Test
    @DisplayName("should save cart item for later and keep one wishlist entry on repeated saves")
    void shouldSaveCartItemForLaterWithoutDuplicatingWishlist() throws Exception {
        String token = signUpAndAuthenticate("save-for-later");
        Long productId = findSeededProductIdBySku("ELC-1003");
        CartAddForm addForm = new CartAddForm();
        addForm.setProductId(productId);
        addForm.setQuantity(3);

        MvcResult added = mockMvc.perform(post("/api/v1/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(addForm)))
                .andExpect(status().isCreated())
                .andReturn();
        long cartItemId = objectMapper.readTree(added.getResponse().getContentAsString())
                .path("data").path("items").get(0).path("id").asLong();

        mockMvc.perform(post("/api/v1/cart/save-for-later/{itemId}", cartItemId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalItems").value(0));
        mockMvc.perform(get("/api/v1/wishlist")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)));

        addForm.setQuantity(2);
        MvcResult addedAgain = mockMvc.perform(post("/api/v1/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(addForm)))
                .andExpect(status().isCreated())
                .andReturn();
        long secondCartItemId = objectMapper.readTree(addedAgain.getResponse().getContentAsString())
                .path("data").path("items").get(0).path("id").asLong();

        mockMvc.perform(post("/api/v1/cart/save-for-later/{itemId}", secondCartItemId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalItems").value(0));
        mockMvc.perform(get("/api/v1/wishlist")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)));
        mockMvc.perform(delete("/api/v1/wishlist/{productId}", productId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/wishlist")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));
    }

    /**
     * Verifies a guest-cart merge containing a missing product fails atomically without adding earlier valid lines.
     *
     * @throws Exception if a MockMvc request fails
     */
    @Test
    @DisplayName("should roll back all guest cart merge lines when a product no longer exists")
    void shouldRollbackGuestCartMergeWhenProductIsMissing() throws Exception {
        String token = signUpAndAuthenticate("guest-cart-missing");
        CartMergeForm merge = new CartMergeForm();
        merge.setItems(java.util.List.of(
                mergeItem(findSeededProductIdBySku("ELC-1002"), 1),
                mergeItem(Long.MAX_VALUE, 1)));

        mockMvc.perform(post("/api/v1/cart/merge")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(merge)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/cart")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(0)));
    }

    /**
     * Verifies zero-stock products are skipped and inactive products are hidden as not found with atomic rollback.
     *
     * @throws Exception if a MockMvc request fails
     */
    @Test
    @DisplayName("should skip zero-stock guest items and roll back merge when an inactive product is requested")
    void shouldHandleZeroStockAndInactiveGuestCartProducts() throws Exception {
        String customerToken = signUpAndAuthenticate("guest-cart-inactive");
        Long zeroStockProductId = createAdminProduct(0);
        Long inactiveProductId = createAdminProduct(5);
        String adminToken = loginAndVerify2fa("admin@amazonmvp.com", "Admin@123").getAccessToken();

        CartMergeForm zeroStockMerge = new CartMergeForm();
        zeroStockMerge.setItems(java.util.List.of(mergeItem(zeroStockProductId, 2)));
        mockMvc.perform(post("/api/v1/cart/merge")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(zeroStockMerge)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(0)));

        mockMvc.perform(delete("/api/v1/admin/products/{productId}", inactiveProductId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken)))
                .andExpect(status().isOk());
        CartMergeForm inactiveMerge = new CartMergeForm();
        inactiveMerge.setItems(java.util.List.of(
                mergeItem(findSeededProductIdBySku("ELC-1002"), 1),
                mergeItem(inactiveProductId, 1)));
        mockMvc.perform(post("/api/v1/cart/merge")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(inactiveMerge)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/cart")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(0)));
    }

    /**
     * Verifies a customer cannot save another customer's cart row to their wishlist.
     *
     * @throws Exception if a MockMvc request fails
     */
    @Test
    @DisplayName("should prevent saving another user's cart item for later")
    void shouldPreventSaveForLaterOnForeignCartItem() throws Exception {
        String ownerToken = signUpAndAuthenticate("save-for-later-owner");
        String attackerToken = signUpAndAuthenticate("save-for-later-attacker");
        CartAddForm addForm = new CartAddForm();
        addForm.setProductId(findSeededProductIdBySku("ELC-1004"));
        addForm.setQuantity(1);
        MvcResult added = mockMvc.perform(post("/api/v1/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(addForm)))
                .andExpect(status().isCreated())
                .andReturn();
        long ownerItemId = objectMapper.readTree(added.getResponse().getContentAsString())
                .path("data").path("items").get(0).path("id").asLong();

        mockMvc.perform(post("/api/v1/cart/save-for-later/{itemId}", ownerItemId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(attackerToken)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/wishlist")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(attackerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));
        mockMvc.perform(get("/api/v1/cart")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(ownerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)));
    }

    private CartMergeItemForm mergeItem(Long productId, int quantity) {
        CartMergeItemForm item = new CartMergeItemForm();
        item.setProductId(productId);
        item.setQuantity(quantity);
        return item;
    }

    private AddressCreateForm validAddressForm() {
        AddressCreateForm form = new AddressCreateForm();
        form.setFullName("Integration Test User");
        form.setPhone("+919876543210");
        form.setLine1("101 Test Street");
        form.setCity("Bengaluru");
        form.setState("Karnataka");
        form.setPostalCode("560001");
        form.setCountry("India");
        return form;
    }

    private Long createAdminProduct(int stock) throws Exception {
        String adminToken = loginAndVerify2fa("admin@amazonmvp.com", "Admin@123").getAccessToken();
        ProductCreateForm form = new ProductCreateForm();
        form.setSku("CART-" + UUID.randomUUID().toString().substring(0, 12));
        form.setTitle("Cart Integration Test Product");
        form.setBrand("Cart Test");
        form.setDescription("Temporary product for cart integration scenarios");
        form.setPrice(new BigDecimal("50.00"));
        form.setMrp(new BigDecimal("60.00"));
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

    /**
     * Verifies full address CRUD lifecycle and toggling default shipping address across multiple saved addresses.
     *
     * @throws Exception if any MockMvc request fails
     */
    @Test
    @DisplayName("should perform address CRUD and toggle default shipping address")
    void shouldManageAddressCrudAndDefaultToggle() throws Exception {
        String token = signUpAndAuthenticate("address-user");

        AddressCreateForm firstForm = new AddressCreateForm();
        firstForm.setFullName("Ananya Rao");
        firstForm.setPhone("+919822223333");
        firstForm.setLine1("101 MG Road");
        firstForm.setLandmark("Near Metro Station");
        firstForm.setCity("Bengaluru");
        firstForm.setState("Karnataka");
        firstForm.setPostalCode("560001");
        firstForm.setCountry("India");

        MvcResult firstResult = mockMvc.perform(post("/api/v1/addresses")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(firstForm)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.isDefault").value(true))
                .andExpect(jsonPath("$.data.landmark").value("Near Metro Station"))
                .andReturn();

        Long firstAddressId = objectMapper.readTree(firstResult.getResponse().getContentAsString())
                .path("data")
                .path("id")
                .asLong();

        AddressCreateForm secondForm = new AddressCreateForm();
        secondForm.setFullName("Ananya Rao");
        secondForm.setPhone("+919822224444");
        secondForm.setLine1("22 Park Street");
        secondForm.setCity("Kolkata");
        secondForm.setState("West Bengal");
        secondForm.setPostalCode("700016");
        secondForm.setCountry("India");
        secondForm.setIsDefault(false);

        MvcResult secondResult = mockMvc.perform(post("/api/v1/addresses")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(secondForm)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.isDefault").value(false))
                .andReturn();

        Long secondAddressId = objectMapper.readTree(secondResult.getResponse().getContentAsString())
                .path("data")
                .path("id")
                .asLong();

        AddressUpdateForm demoteOnlyDefault = new AddressUpdateForm();
        demoteOnlyDefault.setIsDefault(false);
        mockMvc.perform(put("/api/v1/addresses/{addressId}", firstAddressId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(demoteOnlyDefault)))
                .andExpect(status().isBadRequest());

        AddressUpdateForm updateForm = new AddressUpdateForm();
        updateForm.setCity("Bengaluru Urban");

        mockMvc.perform(put("/api/v1/addresses/{addressId}", firstAddressId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateForm)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.city").value("Bengaluru Urban"));

        mockMvc.perform(patch("/api/v1/addresses/{addressId}/default", secondAddressId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isDefault").value(true));

        // Re-selecting the same managed default must survive the bulk JPQL clear and dirty checking.
        mockMvc.perform(patch("/api/v1/addresses/{addressId}/default", secondAddressId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isDefault").value(true));

        AddressUpdateForm reselectDefault = new AddressUpdateForm();
        reselectDefault.setIsDefault(true);
        mockMvc.perform(put("/api/v1/addresses/{addressId}", secondAddressId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reselectDefault)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isDefault").value(true));

        mockMvc.perform(get("/api/v1/addresses/{addressId}", firstAddressId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isDefault").value(false));

        mockMvc.perform(delete("/api/v1/addresses/{addressId}", firstAddressId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/addresses")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].id").value(secondAddressId));

        mockMvc.perform(get("/api/v1/addresses")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.isDefault == true)]", hasSize(1)));
    }

    @Test
    @DisplayName("should serialize concurrent default-address changes and preserve exactly one default")
    void shouldPreserveSingleDefaultDuringConcurrentAddressChanges() throws Exception {
        String token = signUpAndAuthenticate("address-default-race");
        Long firstAddressId = createAddressAndGetId(token, validAddressForm());
        AddressCreateForm secondAddress = validAddressForm();
        secondAddress.setPhone("+919876543211");
        secondAddress.setIsDefault(false);
        Long secondAddressId = createAddressAndGetId(token, secondAddress);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<Integer> first = executor.submit(awaitAddressChange(token, firstAddressId, ready, start));
            Future<Integer> second = executor.submit(awaitAddressChange(token, secondAddressId, ready, start));
            org.junit.jupiter.api.Assertions.assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();

            assertEquals(200, first.get(30, TimeUnit.SECONDS));
            assertEquals(200, second.get(30, TimeUnit.SECONDS));
        } finally {
            start.countDown();
            executor.shutdownNow();
            org.junit.jupiter.api.Assertions.assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS));
        }

        mockMvc.perform(get("/api/v1/addresses")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[?(@.isDefault == true)]", hasSize(1)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"12345", "012345", "1234567", "ABC123", "12 3456", " 560001"})
    @DisplayName("should reject invalid Indian PIN codes on address create and update")
    void shouldRejectInvalidIndianPinCodes(String pinCode) throws Exception {
        String token = signUpAndAuthenticate("address-pin-validation");
        Long addressId = createAddressAndGetId(token, validAddressForm());

        AddressCreateForm invalidCreate = validAddressForm();
        invalidCreate.setPostalCode(pinCode);
        mockMvc.perform(post("/api/v1/addresses")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidCreate)))
                .andExpect(status().isBadRequest());

        AddressUpdateForm invalidUpdate = new AddressUpdateForm();
        invalidUpdate.setPostalCode(pinCode);
        mockMvc.perform(put("/api/v1/addresses/{addressId}", addressId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidUpdate)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/addresses/{addressId}", addressId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.postalCode").value("560001"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"100000", "999999"})
    @DisplayName("should accept the minimum and maximum valid Indian PIN values")
    void shouldAcceptIndianPinRangeBoundaries(String pinCode) throws Exception {
        String token = signUpAndAuthenticate("address-pin-boundary");
        AddressCreateForm form = validAddressForm();
        form.setPostalCode(pinCode);

        mockMvc.perform(post("/api/v1/addresses")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.postalCode").value(pinCode));
    }

    private Long createAddressAndGetId(String token, AddressCreateForm form) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/addresses")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("id").asLong();
    }

    private Callable<Integer> awaitAddressChange(
            String token, Long addressId, CountDownLatch ready, CountDownLatch start) {
        return () -> {
            ready.countDown();
            if (!start.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Concurrent address test start barrier timed out");
            }
            return mockMvc.perform(patch("/api/v1/addresses/{addressId}/default", addressId)
                            .header(HttpHeaders.AUTHORIZATION, bearerToken(token)))
                    .andReturn().getResponse().getStatus();
        };
    }

    @Test
    @DisplayName("should reject null and whitespace for every required address create field")
    void shouldRejectNullAndWhitespaceRequiredAddressFields() throws Exception {
        String token = signUpAndAuthenticate("address-required");
        java.util.List<java.util.function.Consumer<AddressCreateForm>> requiredFields = java.util.List.of(
                form -> form.setFullName(null), form -> form.setPhone(null), form -> form.setLine1(null),
                form -> form.setCity(null), form -> form.setState(null), form -> form.setPostalCode(null),
                form -> form.setCountry(null));
        java.util.List<java.util.function.Consumer<AddressCreateForm>> whitespaceFields = java.util.List.of(
                form -> form.setFullName("  "), form -> form.setPhone("  "), form -> form.setLine1("  "),
                form -> form.setCity("  "), form -> form.setState("  "), form -> form.setPostalCode("  "),
                form -> form.setCountry("  "));

        for (var invalidate : requiredFields) {
            AddressCreateForm invalid = validAddressForm();
            invalidate.accept(invalid);
            assertInvalidAddressCreate(token, invalid);
        }
        for (var invalidate : whitespaceFields) {
            AddressCreateForm invalid = validAddressForm();
            invalidate.accept(invalid);
            assertInvalidAddressCreate(token, invalid);
        }
    }

    @Test
    @DisplayName("should accept exact maximum valid length for every address field on create and update")
    void shouldAcceptExactMaximumAddressFieldLengths() throws Exception {
        String token = signUpAndAuthenticate("address-boundaries");
        AddressCreateForm form = validAddressForm();
        form.setFullName("N".repeat(100));
        // The phone regex caps digits at 15, so the longest pattern-valid value is '+' plus 15 digits (16 chars).
        form.setPhone("+123456789012345");
        form.setLine1("L".repeat(255));
        form.setLine2("2".repeat(255));
        form.setLandmark("M".repeat(255));
        form.setCity("C".repeat(100));
        form.setState("S".repeat(100));
        form.setPostalCode("999999");
        form.setCountry("K".repeat(100));
        MvcResult created = mockMvc.perform(post("/api/v1/addresses")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isCreated())
                .andReturn();
        long addressId = objectMapper.readTree(created.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        AddressUpdateForm update = new AddressUpdateForm();
        update.setFullName("U".repeat(100));
        update.setPhone("+123456789012345");
        update.setLine1("A".repeat(255));
        update.setLine2("B".repeat(255));
        update.setLandmark("D".repeat(255));
        update.setCity("C".repeat(100));
        update.setState("T".repeat(100));
        update.setPostalCode("999999");
        update.setCountry("R".repeat(100));
        mockMvc.perform(put("/api/v1/addresses/{addressId}", addressId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("U".repeat(100)))
                .andExpect(jsonPath("$.data.phone").value("+123456789012345"));
    }

    @Test
    @DisplayName("should reject max plus one length for every constrained address create and update field")
    void shouldRejectAddressFieldsLongerThanTheirMaximum() throws Exception {
        String token = signUpAndAuthenticate("address-invalid-boundaries");
        java.util.List<java.util.function.Consumer<AddressCreateForm>> createFieldsTooLong = java.util.List.of(
                form -> form.setFullName("N".repeat(101)), form -> form.setPhone("1".repeat(21)),
                form -> form.setLine1("1".repeat(256)), form -> form.setLine2("2".repeat(256)),
                form -> form.setLandmark("3".repeat(256)), form -> form.setCity("C".repeat(101)),
                form -> form.setState("S".repeat(101)), form -> form.setPostalCode("1000000"),
                form -> form.setCountry("K".repeat(101)));
        for (var invalidate : createFieldsTooLong) {
            AddressCreateForm invalid = validAddressForm();
            invalidate.accept(invalid);
            assertInvalidAddressCreate(token, invalid);
        }

        AddressCreateForm valid = validAddressForm();
        MvcResult created = mockMvc.perform(post("/api/v1/addresses")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(valid)))
                .andExpect(status().isCreated())
                .andReturn();
        long addressId = objectMapper.readTree(created.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        java.util.List<java.util.function.Consumer<AddressUpdateForm>> updateFieldsTooLong = java.util.List.of(
                form -> form.setFullName("N".repeat(101)), form -> form.setPhone("1".repeat(21)),
                form -> form.setLine1("1".repeat(256)), form -> form.setLine2("2".repeat(256)),
                form -> form.setLandmark("3".repeat(256)), form -> form.setCity("C".repeat(101)),
                form -> form.setState("S".repeat(101)), form -> form.setPostalCode("1000000"),
                form -> form.setCountry("K".repeat(101)));
        for (var invalidate : updateFieldsTooLong) {
            AddressUpdateForm invalid = new AddressUpdateForm();
            invalidate.accept(invalid);
            assertInvalidAddressUpdate(token, addressId, invalid);
        }

        AddressUpdateForm invalidPhone = new AddressUpdateForm();
        invalidPhone.setPhone("123456");
        assertInvalidAddressUpdate(token, addressId, invalidPhone);
    }

    @Test
    @DisplayName("should reject empty and whitespace-only address updates")
    void shouldRejectNoOpAddressUpdates() throws Exception {
        String token = signUpAndAuthenticate("address-noop");
        MvcResult created = mockMvc.perform(post("/api/v1/addresses")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validAddressForm())))
                .andExpect(status().isCreated())
                .andReturn();
        long addressId = objectMapper.readTree(created.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        for (String body : List.of("{}", "{\"fullName\":null}", "{\"line1\":\"   \"}",
                "{\"city\":\"\\t\\n\"}", "{\"phone\":\"\"}")) {
            mockMvc.perform(put("/api/v1/addresses/{addressId}", addressId)
                            .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }
    }

    private void assertInvalidAddressCreate(String token, AddressCreateForm form) throws Exception {
        mockMvc.perform(post("/api/v1/addresses")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isBadRequest());
    }

    private void assertInvalidAddressUpdate(String token, long addressId, AddressUpdateForm form) throws Exception {
        mockMvc.perform(put("/api/v1/addresses/{addressId}", addressId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isBadRequest());
    }

    /**
     * Verifies adding a cart quantity exceeding available stock returns HTTP 409 Conflict.
     *
     * @throws Exception if any MockMvc request fails
     */
    @Test
    @DisplayName("should reject adding cart quantity exceeding available stock with 409 Conflict")
    void shouldRejectCartQuantityExceedingStock() throws Exception {
        String token = signUpAndAuthenticate("stock-user");
        Long lowStockProductId = findSeededProductIdBySku("HMK-3003");

        CartAddForm form = new CartAddForm();
        form.setProductId(lowStockProductId);
        form.setQuantity(15);

        mockMvc.perform(post("/api/v1/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(409));
    }

    /**
     * Verifies adding the same product twice to the wishlist fails with HTTP 409 Conflict.
     *
     * @throws Exception if any MockMvc request fails
     */
    @Test
    @DisplayName("should reject duplicate wishlist item with 409 Conflict")
    void shouldRejectDuplicateWishlistItem() throws Exception {
        String token = signUpAndAuthenticate("dup-wish");
        Long productId = findSeededProductIdBySku("ELC-1004");

        WishlistItemCreateForm form = new WishlistItemCreateForm();
        form.setProductId(productId);

        mockMvc.perform(post("/api/v1/wishlist")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/wishlist")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(409));
    }

    /**
     * Verifies User B cannot update or delete User A's address, returning 404 Not Found for IDOR isolation.
     *
     * @throws Exception if any MockMvc request fails
     */
    @Test
    @DisplayName("should prevent User B from updating or deleting User A address")
    void shouldPreventIdorAccessToAnotherUsersAddress() throws Exception {
        String userAToken = signUpAndAuthenticate("idor-owner");
        String userBToken = signUpAndAuthenticate("idor-attacker");

        AddressCreateForm createForm = new AddressCreateForm();
        createForm.setFullName("Owner User");
        createForm.setPhone("+919833334444");
        createForm.setLine1("99 Brigade Road");
        createForm.setCity("Bengaluru");
        createForm.setState("Karnataka");
        createForm.setPostalCode("560025");
        createForm.setCountry("India");

        MvcResult createResult = mockMvc.perform(post("/api/v1/addresses")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(userAToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createForm)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode createdData = objectMapper.readTree(createResult.getResponse().getContentAsString()).path("data");
        Long ownerAddressId = createdData.path("id").asLong();

        AddressUpdateForm updateForm = new AddressUpdateForm();
        updateForm.setCity("Tampered City");

        mockMvc.perform(put("/api/v1/addresses/{addressId}", ownerAddressId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(userBToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateForm)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(delete("/api/v1/addresses/{addressId}", ownerAddressId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(userBToken)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(404));
    }
}
