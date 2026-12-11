package com.amazon.mvp.integration;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.OrderStatus;
import com.amazon.mvp.enums.PaymentMethod;
import com.amazon.mvp.enums.ReturnStatus;
import com.amazon.mvp.enums.ReturnType;
import com.amazon.mvp.form.OrderCreateForm;
import com.amazon.mvp.form.OrderStatusUpdateForm;
import com.amazon.mvp.form.PaymentInitiateForm;
import com.amazon.mvp.form.ReturnDecisionForm;
import com.amazon.mvp.form.ReturnRequestCreateForm;
import com.amazon.mvp.repository.UserRepository;
import com.amazon.mvp.security.JwtService;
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
 * Full-stack integration tests for customer return requests and administrative inspection/refund lifecycle.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Return Lifecycle Integration Tests")
class ReturnLifecycleIntegrationTest extends IntegrationTestSupport {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtService jwtService;

    /**
     * Verifies partial return submission, over-return rejection, admin approve/receive+restock/refund, and customer visibility.
     *
     * @throws Exception if MockMvc requests fail
     */
    @Test
    @DisplayName("should complete partial return request, block over-return, restock, and refund")
    void shouldCompleteReturnAndRefundLifecycle() throws Exception {
        String customerToken = signUpAndAuthenticate("return-flow");
        Long productId = findSeededProductIdBySku("ELC-1001");

        OrderCreateForm.OrderItemForm item = new OrderCreateForm.OrderItemForm();
        item.setProductId(productId);
        item.setQuantity(2);

        OrderCreateForm orderForm = new OrderCreateForm();
        orderForm.setItems(List.of(item));
        orderForm.setShippingFullName("Sneha Kulkarni");
        orderForm.setShippingPhone("+919876543210");
        orderForm.setShippingLine1("21 FC Road");
        orderForm.setShippingCity("Pune");
        orderForm.setShippingState("Maharashtra");
        orderForm.setShippingPostalCode("411004");
        orderForm.setShippingCountry("India");

        MvcResult orderResult = mockMvc.perform(post("/api/v1/orders")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderForm)))
                .andExpect(status().isCreated())
                .andReturn();
        var orderData = objectMapper.readTree(orderResult.getResponse().getContentAsString()).path("data");
        long orderId = orderData.path("id").asLong();
        long orderItemId = orderData.path("items").get(0).path("id").asLong();

        PaymentInitiateForm codForm = new PaymentInitiateForm();
        codForm.setOrderId(orderId);
        codForm.setPaymentMethod(PaymentMethod.COD);
        codForm.setIdempotencyKey("cod-ret-" + UUID.randomUUID());
        mockMvc.perform(post("/api/v1/payments/initiate")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(codForm)))
                .andExpect(status().isCreated());

        User admin = userRepository.findByEmailIgnoreCase("admin@amazonmvp.com")
                .orElseThrow(() -> new IllegalStateException("Seeded admin missing"));
        String adminToken = jwtService.generateAccessToken(admin);

        OrderStatusUpdateForm ship = new OrderStatusUpdateForm();
        ship.setStatus(OrderStatus.SHIPPED);
        mockMvc.perform(patch("/api/v1/admin/orders/{orderId}/status", orderId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ship)))
                .andExpect(status().isOk());

        OrderStatusUpdateForm deliver = new OrderStatusUpdateForm();
        deliver.setStatus(OrderStatus.DELIVERED);
        mockMvc.perform(patch("/api/v1/admin/orders/{orderId}/status", orderId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(deliver)))
                .andExpect(status().isOk());

        ReturnRequestCreateForm.ReturnLineItemForm partialLine = new ReturnRequestCreateForm.ReturnLineItemForm();
        partialLine.setOrderItemId(orderItemId);
        partialLine.setQuantity(1);
        ReturnRequestCreateForm returnForm = new ReturnRequestCreateForm();
        returnForm.setReturnType(ReturnType.REFUND);
        returnForm.setReason("One unit arrived with scratched casing");
        returnForm.setItems(List.of(partialLine));

        MvcResult returnResult = mockMvc.perform(post("/api/v1/orders/{orderId}/returns", orderId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(returnForm)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("REQUESTED"))
                .andReturn();
        long returnId = objectMapper.readTree(returnResult.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        ReturnRequestCreateForm.ReturnLineItemForm excessLine = new ReturnRequestCreateForm.ReturnLineItemForm();
        excessLine.setOrderItemId(orderItemId);
        excessLine.setQuantity(2);
        returnForm.setItems(List.of(excessLine));
        mockMvc.perform(post("/api/v1/orders/{orderId}/returns", orderId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(returnForm)))
                .andExpect(status().isConflict());

        ReturnDecisionForm approve = new ReturnDecisionForm();
        approve.setStatus(ReturnStatus.APPROVED);
        approve.setAdminNote("Pickup scheduled");
        mockMvc.perform(patch("/api/v1/admin/returns/{returnId}", returnId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(approve)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        ReturnDecisionForm receive = new ReturnDecisionForm();
        receive.setStatus(ReturnStatus.RECEIVED);
        receive.setRestock(true);
        mockMvc.perform(patch("/api/v1/admin/returns/{returnId}", returnId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(receive)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RECEIVED"))
                .andExpect(jsonPath("$.data.restocked").value(true));

        ReturnDecisionForm refund = new ReturnDecisionForm();
        refund.setStatus(ReturnStatus.REFUNDED);
        mockMvc.perform(patch("/api/v1/admin/returns/{returnId}", returnId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(refund)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REFUNDED"));

        mockMvc.perform(get("/api/v1/returns")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].status", hasItem("REFUNDED")));
    }
}
