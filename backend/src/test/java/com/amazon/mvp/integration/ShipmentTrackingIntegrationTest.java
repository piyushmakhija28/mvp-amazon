package com.amazon.mvp.integration;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amazon.mvp.enums.OrderStatus;
import com.amazon.mvp.enums.PaymentMethod;
import com.amazon.mvp.form.CartAddForm;
import com.amazon.mvp.form.OrderCreateForm;
import com.amazon.mvp.form.OrderStatusUpdateForm;
import com.amazon.mvp.form.PaymentInitiateForm;
import com.amazon.mvp.security.JwtService;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.repository.UserRepository;
import java.util.List;
import java.util.UUID;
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
 * Full-stack integration tests for shipment tracking metadata and customer order notifications.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Shipment Tracking and Order Notifications Integration Tests")
class ShipmentTrackingIntegrationTest extends IntegrationTestSupport {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtService jwtService;

    /**
     * Verifies admin shipment updates persist tracking metadata and emit customer notifications visible via /users/me/notifications.
     *
     * @throws Exception if MockMvc requests fail
     */
    @Test
    @DisplayName("should persist shipment tracking, reject unsafe tracking URLs, and emit customer notifications")
    void shouldPersistTrackingAndEmitNotifications() throws Exception {
        String customerToken = signUpAndAuthenticate("ship-track");
        Long productId = findSeededProductIdBySku("ELC-1001");

        CartAddForm addForm = new CartAddForm();
        addForm.setProductId(productId);
        addForm.setQuantity(1);
        mockMvc.perform(post("/api/v1/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(addForm)))
                .andExpect(status().isCreated());

        OrderCreateForm.OrderItemForm itemForm = new OrderCreateForm.OrderItemForm();
        itemForm.setProductId(productId);
        itemForm.setQuantity(1);

        OrderCreateForm orderForm = new OrderCreateForm();
        orderForm.setItems(List.of(itemForm));
        orderForm.setShippingFullName("Ananya Rao");
        orderForm.setShippingPhone("+919876543210");
        orderForm.setShippingLine1("42 MG Road");
        orderForm.setShippingCity("Bengaluru");
        orderForm.setShippingState("Karnataka");
        orderForm.setShippingPostalCode("560001");
        orderForm.setShippingCountry("India");
        MvcResult orderResult = mockMvc.perform(post("/api/v1/orders")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderForm)))
                .andExpect(status().isCreated())
                .andReturn();
        long orderId = objectMapper.readTree(orderResult.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        PaymentInitiateForm codForm = new PaymentInitiateForm();
        codForm.setOrderId(orderId);
        codForm.setPaymentMethod(PaymentMethod.COD);
        codForm.setIdempotencyKey("cod-ship-" + UUID.randomUUID());
        mockMvc.perform(post("/api/v1/payments/initiate")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(codForm)))
                .andExpect(status().isCreated());

        User admin = userRepository.findByEmailIgnoreCase("admin@amazonmvp.com")
                .orElseThrow(() -> new IllegalStateException("Seeded admin missing"));
        String adminToken = jwtService.generateAccessToken(admin);

        OrderStatusUpdateForm unsafeTracking = new OrderStatusUpdateForm();
        unsafeTracking.setStatus(OrderStatus.SHIPPED);
        unsafeTracking.setTrackingUrl("javascript:alert(1)");
        mockMvc.perform(patch("/api/v1/admin/orders/{orderId}/status", orderId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(unsafeTracking)))
                .andExpect(status().isBadRequest());

        OrderStatusUpdateForm shipForm = new OrderStatusUpdateForm();
        shipForm.setStatus(OrderStatus.SHIPPED);
        shipForm.setShippingCarrier("Delhivery");
        shipForm.setTrackingNumber("DLV-2026-9988");
        shipForm.setTrackingUrl("https://www.delhivery.com/track/package/DLV-2026-9988");
        mockMvc.perform(patch("/api/v1/admin/orders/{orderId}/status", orderId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(shipForm)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.shippingCarrier").value("Delhivery"))
                .andExpect(jsonPath("$.data.trackingNumber").value("DLV-2026-9988"))
                .andExpect(jsonPath("$.data.shippedAt").isNotEmpty());

        OrderStatusUpdateForm deliverForm = new OrderStatusUpdateForm();
        deliverForm.setStatus(OrderStatus.DELIVERED);
        mockMvc.perform(patch("/api/v1/admin/orders/{orderId}/status", orderId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(deliverForm)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deliveredAt").isNotEmpty());

        mockMvc.perform(get("/api/v1/orders/{orderId}", orderId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.shippingCarrier").value("Delhivery"))
                .andExpect(jsonPath("$.data.trackingNumber").value("DLV-2026-9988"))
                .andExpect(jsonPath("$.data.trackingUrl").value("https://www.delhivery.com/track/package/DLV-2026-9988"))
                .andExpect(jsonPath("$.data.shippedAt").isNotEmpty())
                .andExpect(jsonPath("$.data.deliveredAt").isNotEmpty());

        mockMvc.perform(get("/api/v1/users/me/notifications")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].eventType",
                        hasItem("ORDER_PLACED")))
                .andExpect(jsonPath("$.data.content[*].eventType",
                        hasItem("ORDER_SHIPPED")))
                .andExpect(jsonPath("$.data.content[*].eventType",
                        hasItem("ORDER_DELIVERED")));
    }
}
