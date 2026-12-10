package com.amazon.mvp.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amazon.mvp.enums.OrderStatus;
import com.amazon.mvp.enums.PaymentMethod;
import com.amazon.mvp.form.LoginForm;
import com.amazon.mvp.form.OrderCreateForm;
import com.amazon.mvp.form.OrderStatusUpdateForm;
import com.amazon.mvp.form.PaymentInitiateForm;
import com.amazon.mvp.form.PaymentVerifyForm;
import com.amazon.mvp.form.CartAddForm;
import com.amazon.mvp.form.AddressCreateForm;
import com.amazon.mvp.form.AddressUpdateForm;
import com.amazon.mvp.form.ProductCreateForm;
import com.amazon.mvp.form.SignUpForm;
import com.amazon.mvp.form.VerifyOtpForm;
import com.amazon.mvp.repository.InvoiceRepository;
import com.amazon.mvp.repository.PaymentTransactionRepository;
import com.amazon.mvp.enums.PaymentStatus;
import com.amazon.mvp.service.impl.InventoryReservationCleanupService;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

/**
 * End-to-end MockMvc integration tests covering order checkout, 18% GST math,
 * simulated payment gateway flows, stock lifecycle, PDF invoice generation, and cross-user isolation.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Checkout, Payment & GST Invoice Integration Tests")
class CheckoutPaymentInvoiceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private PaymentTransactionRepository paymentTransactionRepository;

    @Autowired
    private InventoryReservationCleanupService inventoryReservationCleanupService;

    /**
     * Verifies the complete positive checkout flow: order placement with 18% GST,
     * idempotent UPI payment initiation, OTP verification, stock deduction, and GST PDF download.
     *
     * @throws Exception if MockMvc execution fails
     */
    @Test
    @DisplayName("should place order, verify 18% GST, complete idempotent UPI payment, decrement stock, and download PDF invoice")
    void shouldCompleteCheckoutPayViaUpiVerifyAndDownloadGstInvoice() throws Exception {
        Long productId = createTestProduct(10, new BigDecimal("1000.00"));
        String token = registerAndLoginCustomer("buyer-upi-" + UUID.randomUUID() + "@example.com");
        addCartItem(token, productId, 5);

        OrderCreateForm orderForm = buildOrderForm(productId, 2);
        MvcResult orderResult = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderForm)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("PAYMENT_PENDING"))
                .andExpect(jsonPath("$.data.timeline[0].status").value("PAYMENT_PENDING"))
                .andExpect(jsonPath("$.data.timeline[0].note").value("Order created and awaiting payment"))
                .andExpect(jsonPath("$.data.timeline[0].changedAt").isNotEmpty())
                .andExpect(jsonPath("$.data.subtotal").value(2000.00))
                .andExpect(jsonPath("$.data.cgstAmount").value(180.00))
                .andExpect(jsonPath("$.data.sgstAmount").value(180.00))
                .andExpect(jsonPath("$.data.shippingFee").value(0.00))
                .andExpect(jsonPath("$.data.grandTotal").value(2360.00))
                .andReturn();

        Long orderId = readJson(orderResult).path("data").path("id").asLong();
        String idempotencyKey = "idem-" + UUID.randomUUID();

        PaymentInitiateForm initiateForm = new PaymentInitiateForm();
        initiateForm.setOrderId(orderId);
        initiateForm.setPaymentMethod(PaymentMethod.UPI);
        initiateForm.setIdempotencyKey(idempotencyKey);
        initiateForm.setUpiId("customer@okicici");

        MvcResult firstInitResult = mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(initiateForm)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("OTP_REQUIRED"))
                .andExpect(jsonPath("$.data.requiresOtp").value(true))
                .andExpect(jsonPath("$.data.devOtpHint").isNotEmpty())
                .andReturn();

        JsonNode firstPayment = readJson(firstInitResult).path("data");
        String transactionId = firstPayment.path("transactionId").asText();
        String otpCode = firstPayment.path("devOtpHint").asText();
        Long postCheckoutProductId = createTestProduct(5, new BigDecimal("250.00"));
        addCartItem(token, postCheckoutProductId, 1);

        MvcResult idempotentResult = mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(initiateForm)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.transactionId").value(transactionId))
                .andReturn();
        assertThat(readJson(idempotentResult).path("data").path("transactionId").asText()).isEqualTo(transactionId);

        PaymentVerifyForm verifyForm = new PaymentVerifyForm();
        verifyForm.setTransactionId(transactionId);
        verifyForm.setOtpCode(otpCode);
        verifyForm.setSimulateOutcome("SUCCESS");

        mockMvc.perform(post("/api/v1/payments/verify")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyForm)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUCCEEDED"));

        mockMvc.perform(post("/api/v1/payments/verify")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyForm)))
                .andExpect(status().isConflict());

        var storedInvoice = invoiceRepository.findWithLinesByOrderId(orderId).orElseThrow();
        assertThat(storedInvoice.getInvoiceNumber()).isEqualTo("INV-" + readJson(orderResult).path("data").path("orderNumber").asText());
        assertThat(storedInvoice.getSellerName()).isNotBlank();
        assertThat(storedInvoice.getBuyerName()).isEqualTo("Aarav Sharma");
        assertThat(storedInvoice.getIssuedAt()).isNotNull();
        assertThat(storedInvoice.getLines()).hasSize(1);
        assertThat(storedInvoice.getLines().get(0).getGstRatePercent()).isEqualByComparingTo("18.00");
        assertThat(storedInvoice.getLines().get(0).getHsnCode()).isEqualTo("85183000");
        assertThat(storedInvoice.getLines().get(0).getCgstRatePercent()).isEqualByComparingTo("9.00");
        assertThat(storedInvoice.getLines().get(0).getSgstRatePercent()).isEqualByComparingTo("9.00");
        LocalDateTime invoiceIssuedAt = storedInvoice.getIssuedAt();

        MvcResult remainingCart = mockMvc.perform(get("/api/v1/cart").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn();
        JsonNode remainingItems = readJson(remainingCart).path("data").path("items");
        assertThat(remainingItems.size()).isEqualTo(2);
        boolean retainedPurchasedProductRemainder = false;
        boolean retainedPostCheckoutProduct = false;
        for (JsonNode item : remainingItems) {
            if (item.path("productId").asLong() == productId) {
                retainedPurchasedProductRemainder = item.path("quantity").asInt() == 3;
            }
            if (item.path("productId").asLong() == postCheckoutProductId) {
                retainedPostCheckoutProduct = item.path("quantity").asInt() == 1;
            }
        }
        assertThat(retainedPurchasedProductRemainder).isTrue();
        assertThat(retainedPostCheckoutProduct).isTrue();

        mockMvc.perform(get("/api/v1/orders/{orderId}", orderId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"))
                .andExpect(jsonPath("$.data.timeline.length()").value(2))
                .andExpect(jsonPath("$.data.timeline[0].status").value("PAYMENT_PENDING"))
                .andExpect(jsonPath("$.data.timeline[1].status").value("PAID"))
                .andExpect(jsonPath("$.data.timeline[1].note").value("Payment verified via UPI"))
                .andExpect(jsonPath("$.data.invoiceNumber").isNotEmpty());

        assertProductStock(productId, 8);

        mockMvc.perform(get("/api/v1/invoices/{orderId}", orderId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderId").value(orderId))
                .andExpect(jsonPath("$.data.subtotal").value(2000.00))
                .andExpect(jsonPath("$.data.cgstAmount").value(180.00))
                .andExpect(jsonPath("$.data.sgstAmount").value(180.00))
                .andExpect(jsonPath("$.data.grandTotal").value(2360.00));

        MvcResult pdfResult = mockMvc.perform(get("/api/v1/invoices/{orderId}/pdf", orderId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn();

        byte[] pdfBytes = pdfResult.getResponse().getContentAsByteArray();
        assertThat(pdfBytes.length).isGreaterThan(100);
        assertThat(new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        PdfReader pdfReader = new PdfReader(pdfBytes);
        String pdfText = new PdfTextExtractor(pdfReader).getTextFromPage(1);
        pdfReader.close();
        String compactPdfText = pdfText.replaceAll("\\s+", "");
        assertThat(pdfText).contains("GSTIN: 29AABCA1234F1Z5", "INR 180.00");
        assertThat(compactPdfText).contains("85183000", "CGST9.00%+SGST9.00%");

        String adminToken = loginWith2fa("admin@amazonmvp.com", "Admin@123");
        for (OrderStatus nextStatus : List.of(OrderStatus.CONFIRMED, OrderStatus.SHIPPED)) {
            OrderStatusUpdateForm statusForm = new OrderStatusUpdateForm();
            statusForm.setStatus(nextStatus);
            statusForm.setNote("Verify issued invoice remains stable");
            mockMvc.perform(patch("/api/v1/admin/orders/{orderId}/status", orderId)
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(statusForm)))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(get("/api/v1/orders/{orderId}", orderId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.timeline.length()").value(4))
                .andExpect(jsonPath("$.data.timeline[2].status").value("CONFIRMED"))
                .andExpect(jsonPath("$.data.timeline[2].note").value("Verify issued invoice remains stable"))
                .andExpect(jsonPath("$.data.timeline[3].status").value("SHIPPED"));

        MvcResult stableInvoiceResult = mockMvc.perform(get("/api/v1/invoices/{orderId}", orderId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.buyerName").value("Aarav Sharma"))
                .andExpect(jsonPath("$.data.items[0].gstRatePercent").value(18.00))
                .andExpect(jsonPath("$.data.items[0].hsnCode").value("85183000"))
                .andReturn();
        LocalDateTime returnedIssuedAt = LocalDateTime.parse(
                readJson(stableInvoiceResult).path("data").path("issuedAt").asText());
        assertThat(returnedIssuedAt).isEqualTo(invoiceIssuedAt);
    }

    @Test
    @DisplayName("should apply IGST and persist its rate snapshot for an inter-state COD order")
    void shouldApplyInterStateIgstAndPersistInvoiceTaxSnapshot() throws Exception {
        Long productId = createTestProduct(5, new BigDecimal("1000.00"));
        String token = registerAndLoginCustomer("interstate-gst-" + UUID.randomUUID() + "@example.com");
        OrderCreateForm orderForm = buildOrderForm(productId, 1);
        orderForm.setShippingState("West Bengal");

        MvcResult orderResult = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderForm)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.cgstAmount").value(0.00))
                .andExpect(jsonPath("$.data.sgstAmount").value(0.00))
                .andExpect(jsonPath("$.data.igstAmount").value(180.00))
                .andExpect(jsonPath("$.data.items[0].igstRatePercent").value(18.00))
                .andReturn();
        Long orderId = readJson(orderResult).path("data").path("id").asLong();

        PaymentInitiateForm cod = new PaymentInitiateForm();
        cod.setOrderId(orderId);
        cod.setPaymentMethod(PaymentMethod.COD);
        cod.setIdempotencyKey("interstate-cod-" + UUID.randomUUID());
        mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cod)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/invoices/{orderId}", orderId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.igstAmount").value(180.00))
                .andExpect(jsonPath("$.data.placeOfSupply").value("West Bengal"))
                .andExpect(jsonPath("$.data.items[0].hsnCode").value("85183000"))
                .andExpect(jsonPath("$.data.items[0].igstRatePercent").value(18.00));
    }

    /**
     * Verifies COD payments confirm immediately with stock deduction and that cancelling
     * a PAID order restores deducted product inventory.
     *
     * @throws Exception if MockMvc execution fails
     */
    @Test
    @DisplayName("should process COD payment immediately and restore stock when PAID order is cancelled")
    void shouldProcessCodAndRestoreStockOnPaidOrderCancel() throws Exception {
        Long productId = createTestProduct(10, new BigDecimal("1000.00"));
        String token = registerAndLoginCustomer("buyer-cod-" + UUID.randomUUID() + "@example.com");
        addCartItem(token, productId, 1);

        MvcResult codOrderResult = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildOrderForm(productId, 1))))
                .andExpect(status().isCreated())
                .andReturn();

        Long codOrderId = readJson(codOrderResult).path("data").path("id").asLong();
        assertReservationState(productId, codOrderId, 1, "ACTIVE");

        PaymentInitiateForm codForm = new PaymentInitiateForm();
        codForm.setOrderId(codOrderId);
        codForm.setPaymentMethod(PaymentMethod.COD);
        codForm.setIdempotencyKey("cod-" + UUID.randomUUID());

        MvcResult codPaymentResult = mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(codForm)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("COLLECTION_PENDING"))
                .andExpect(jsonPath("$.data.requiresOtp").value(false))
                .andReturn();

        mockMvc.perform(get("/api/v1/cart").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isEmpty());

        assertProductStock(productId, 9);

        mockMvc.perform(post("/api/v1/orders/{orderId}/cancel", codOrderId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.timeline.length()").value(3))
                .andExpect(jsonPath("$.data.timeline[0].status").value("PAYMENT_PENDING"))
                .andExpect(jsonPath("$.data.timeline[1].status").value("CONFIRMED"))
                .andExpect(jsonPath("$.data.timeline[2].status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.timeline[2].note").value("Order cancelled by user"));
        assertProductStock(productId, 10);
        assertReservationState(productId, codOrderId, 0, "RESTOCKED");
        assertThat(paymentTransactionRepository.findByTransactionId(
                readJson(codPaymentResult).path("data").path("transactionId").asText())
                .orElseThrow().getStatus()).isEqualTo(PaymentStatus.CANCELLED);

        MvcResult cardOrderResult = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildOrderForm(productId, 3))))
                .andExpect(status().isCreated())
                .andReturn();

        Long cardOrderId = readJson(cardOrderResult).path("data").path("id").asLong();

        PaymentInitiateForm cardForm = new PaymentInitiateForm();
        cardForm.setOrderId(cardOrderId);
        cardForm.setPaymentMethod(PaymentMethod.CARD);
        cardForm.setIdempotencyKey("card-" + UUID.randomUUID());
        cardForm.setCardLast4("4242");
        cardForm.setCardNetwork("VISA");

        MvcResult cardInitResult = mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cardForm)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode cardPayment = readJson(cardInitResult).path("data");
        PaymentVerifyForm verifyForm = new PaymentVerifyForm();
        verifyForm.setTransactionId(cardPayment.path("transactionId").asText());
        verifyForm.setOtpCode(cardPayment.path("devOtpHint").asText());
        verifyForm.setSimulateOutcome("SUCCESS");

        mockMvc.perform(post("/api/v1/payments/verify")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyForm)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUCCEEDED"));

        assertProductStock(productId, 7);
        assertReservationState(productId, cardOrderId, 0, "CONSUMED");

        mockMvc.perform(post("/api/v1/orders/{orderId}/cancel", cardOrderId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        assertProductStock(productId, 10);
        assertReservationState(productId, cardOrderId, 0, "RESTOCKED");
        assertThat(paymentTransactionRepository.findByTransactionId(cardPayment.path("transactionId").asText())
                .orElseThrow().getStatus()).isEqualTo(PaymentStatus.REFUND_INITIATED);
    }

    @Test
    @DisplayName("should allow COD at INR 50,000 and reject totals above the COD limit")
    void shouldEnforceCodMaximumOrderTotal() throws Exception {
        Long productId = createTestProduct(5, new BigDecimal("1000.00"));
        String token = registerAndLoginCustomer("buyer-cod-limit-" + UUID.randomUUID() + "@example.com");

        MvcResult acceptedOrder = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildOrderForm(productId, 1))))
                .andExpect(status().isCreated()).andReturn();
        Long acceptedId = readJson(acceptedOrder).path("data").path("id").asLong();
        jdbcTemplate.update("UPDATE orders SET grand_total = ? WHERE id = ?", new BigDecimal("50000.00"), acceptedId);
        PaymentInitiateForm acceptedCod = codPayment(acceptedId, "cod-boundary-" + UUID.randomUUID());
        mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(acceptedCod)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("COLLECTION_PENDING"));

        MvcResult rejectedOrder = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildOrderForm(productId, 1))))
                .andExpect(status().isCreated()).andReturn();
        Long rejectedId = readJson(rejectedOrder).path("data").path("id").asLong();
        jdbcTemplate.update("UPDATE orders SET grand_total = ? WHERE id = ?", new BigDecimal("50000.01"), rejectedId);
        PaymentInitiateForm rejectedCod = codPayment(rejectedId, "cod-over-limit-" + UUID.randomUUID());
        mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rejectedCod)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("COD_LIMIT_EXCEEDED")));
    }

    @Test
    @DisplayName("should snapshot only the authenticated customer's selected saved address")
    void shouldUseOwnedSavedAddressForCheckoutSnapshot() throws Exception {
        Long productId = createTestProduct(5, new BigDecimal("100.00"));
        String ownerToken = registerAndLoginCustomer("address-owner-" + UUID.randomUUID() + "@example.com");
        AddressCreateForm address = new AddressCreateForm();
        address.setFullName("Saved Recipient");
        address.setPhone("+919876543210");
        address.setLine1("Saved Address Road");
        address.setCity("Pune");
        address.setState("Maharashtra");
        address.setPostalCode("411001");
        MvcResult addressResult = mockMvc.perform(post("/api/v1/addresses")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(address)))
                .andExpect(status().isCreated()).andReturn();
        Long addressId = readJson(addressResult).path("data").path("id").asLong();

        OrderCreateForm ownerOrder = buildOrderForm(productId, 1);
        ownerOrder.setAddressId(addressId);
        ownerOrder.setShippingLine1("Forged Client Address");
        MvcResult ownerOrderResult = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ownerOrder)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.shippingLine1").value("Saved Address Road"))
                .andExpect(jsonPath("$.data.shippingFullName").value("Saved Recipient"))
                .andReturn();
        Long ownerOrderId = readJson(ownerOrderResult).path("data").path("id").asLong();
        PaymentInitiateForm codForm = codPayment(ownerOrderId, "address-snapshot-" + UUID.randomUUID());
        mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(codForm)))
                .andExpect(status().isCreated());

        AddressUpdateForm addressUpdate = new AddressUpdateForm();
        addressUpdate.setLine1("Changed Source Address");
        addressUpdate.setCity("Mumbai");
        mockMvc.perform(put("/api/v1/addresses/{addressId}", addressId)
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(addressUpdate)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/orders/{orderId}", ownerOrderId)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.shippingLine1").value("Saved Address Road"))
                .andExpect(jsonPath("$.data.shippingCity").value("Pune"));
        mockMvc.perform(get("/api/v1/invoices/{orderId}", ownerOrderId)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.shippingAddress").value(org.hamcrest.Matchers.containsString(
                        "Saved Address Road")))
                .andExpect(jsonPath("$.data.shippingAddress").value(org.hamcrest.Matchers.containsString("Pune")));

        OrderCreateForm addressOnlyOrder = new OrderCreateForm();
        addressOnlyOrder.setAddressId(addressId);
        OrderCreateForm.OrderItemForm addressOnlyItem = new OrderCreateForm.OrderItemForm();
        addressOnlyItem.setProductId(productId);
        addressOnlyItem.setQuantity(1);
        addressOnlyOrder.setItems(List.of(addressOnlyItem));
        mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(addressOnlyOrder)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.shippingLine1").value("Changed Source Address"));

        String otherToken = registerAndLoginCustomer("address-other-" + UUID.randomUUID() + "@example.com");
        OrderCreateForm foreignOrder = buildOrderForm(productId, 1);
        foreignOrder.setAddressId(addressId);
        mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(foreignOrder)))
                .andExpect(status().isNotFound());
    }

    private PaymentInitiateForm codPayment(Long orderId, String idempotencyKey) {
        PaymentInitiateForm form = new PaymentInitiateForm();
        form.setOrderId(orderId);
        form.setPaymentMethod(PaymentMethod.COD);
        form.setIdempotencyKey(idempotencyKey);
        return form;
    }

    /**
     * Verifies order creation fails with HTTP 409 when requested quantity exceeds available stock.
     *
     * @throws Exception if MockMvc execution fails
     */
    @Test
    @DisplayName("should return 409 Conflict when ordering more units than available stock")
    void shouldRejectOrderWhenStockIsInsufficient() throws Exception {
        Long productId = createTestProduct(10, new BigDecimal("1000.00"));
        String token = registerAndLoginCustomer("buyer-stock-" + UUID.randomUUID() + "@example.com");

        mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildOrderForm(productId, 15))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("should create an order from submitted products when the persistent cart is empty")
    void shouldUseSubmittedOrderLinesWhenCartIsEmpty() throws Exception {
        Long productId = createTestProduct(4, new BigDecimal("125.00"));
        String token = registerAndLoginCustomer("order-lines-source-" + UUID.randomUUID() + "@example.com");

        mockMvc.perform(get("/api/v1/cart")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", org.hamcrest.Matchers.hasSize(0)));

        mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildOrderForm(productId, 1))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.items", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].productId").value(productId))
                .andExpect(jsonPath("$.data.status").value("PAYMENT_PENDING"));

        mockMvc.perform(get("/api/v1/cart")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", org.hamcrest.Matchers.hasSize(0)));
    }

    @Test
    @DisplayName("should roll back earlier inventory changes when a later order line cannot settle")
    void shouldRollbackPartialMultiLineInventoryDecrementOnSettlementConflict() throws Exception {
        Long firstProductId = createTestProduct(2, new BigDecimal("100.00"));
        Long laterProductId = createTestProduct(1, new BigDecimal("200.00"));
        String buyerToken = registerAndLoginCustomer("multi-line-atomicity-" + UUID.randomUUID() + "@example.com");
        OrderCreateForm multiLineOrder = buildOrderForm(firstProductId, 1);
        OrderCreateForm.OrderItemForm laterLine = new OrderCreateForm.OrderItemForm();
        laterLine.setProductId(laterProductId);
        laterLine.setQuantity(1);
        multiLineOrder.setItems(List.of(multiLineOrder.getItems().getFirst(), laterLine));
        OrderCreateForm competingMultiLineOrder = buildOrderForm(firstProductId, 1);
        OrderCreateForm.OrderItemForm competingLaterLine = new OrderCreateForm.OrderItemForm();
        competingLaterLine.setProductId(laterProductId);
        competingLaterLine.setQuantity(1);
        competingMultiLineOrder.setItems(List.of(competingMultiLineOrder.getItems().getFirst(), competingLaterLine));
        String competingBuyerToken = registerAndLoginCustomer(
                "multi-line-competitor-" + UUID.randomUUID() + "@example.com");
        List<MvcResult> checkoutResults = runAtSameTime(
                () -> submitOrder(buyerToken, multiLineOrder),
                () -> submitOrder(competingBuyerToken, competingMultiLineOrder));
        assertThat(checkoutResults).extracting(result -> result.getResponse().getStatus())
                .containsExactlyInAnyOrder(201, 409);

        assertProductStock(firstProductId, 2);
        assertProductStock(laterProductId, 1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT reserved_quantity FROM products WHERE id = ?", Integer.class, firstProductId)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT reserved_quantity FROM products WHERE id = ?", Integer.class, laterProductId)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM inventory_reservations WHERE product_id IN (?, ?)",
                Integer.class, firstProductId, laterProductId)).isEqualTo(2);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @DisplayName("should release expired checkout reservations and fail pending payment exactly once")
    void shouldReleaseExpiredCheckoutReservationExactlyOnce() throws Exception {
        Long productId = createTestProduct(3, new BigDecimal("100.00"));
        String token = registerAndLoginCustomer("reservation-expiry-" + UUID.randomUUID() + "@example.com");
        MvcResult orderResult = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildOrderForm(productId, 1))))
                .andExpect(status().isCreated()).andReturn();
        Long orderId = readJson(orderResult).path("data").path("id").asLong();
        PaymentInitiateForm initiate = new PaymentInitiateForm();
        initiate.setOrderId(orderId);
        initiate.setPaymentMethod(PaymentMethod.UPI);
        initiate.setIdempotencyKey("reservation-expiry-" + UUID.randomUUID());
        initiate.setUpiId("buyer@okaxis");
        MvcResult paymentResult = mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(initiate)))
                .andExpect(status().isCreated()).andReturn();
        String transactionId = readJson(paymentResult).path("data").path("transactionId").asText();

        LocalDateTime expiredAt = LocalDateTime.now().minusMinutes(1);
        jdbcTemplate.update("UPDATE orders SET inventory_reservation_expires_at = ? WHERE id = ?",
                Timestamp.valueOf(expiredAt), orderId);
        jdbcTemplate.update("UPDATE inventory_reservations SET expires_at = ? WHERE order_id = ?",
                Timestamp.valueOf(expiredAt), orderId);
        entityManager.clear();

        assertThat(inventoryReservationCleanupService.releaseExpiredReservations(LocalDateTime.now())).isEqualTo(1);
        assertThat(inventoryReservationCleanupService.releaseExpiredReservations(LocalDateTime.now())).isZero();
        assertProductStock(productId, 3);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT reserved_quantity FROM products WHERE id = ?", Integer.class, productId)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM inventory_reservations WHERE order_id = ?", String.class, orderId))
                .isEqualTo("RELEASED");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM payment_transactions WHERE transaction_id = ?", String.class, transactionId))
                .isEqualTo("FAILED");
    }

    private MvcResult submitOrder(String token, OrderCreateForm form) throws Exception {
        return mockMvc.perform(post("/api/v1/orders")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(form))).andReturn();
    }

    private List<MvcResult> runAtSameTime(Callable<MvcResult> first, Callable<MvcResult> second) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<MvcResult> firstResult = executor.submit(awaitStart(first, ready, start));
            Future<MvcResult> secondResult = executor.submit(awaitStart(second, ready, start));
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            return List.of(firstResult.get(30, TimeUnit.SECONDS), secondResult.get(30, TimeUnit.SECONDS));
        } finally {
            start.countDown();
            executor.shutdownNow();
            assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }
    }

    private Callable<MvcResult> awaitStart(Callable<MvcResult> action, CountDownLatch ready, CountDownLatch start) {
        return () -> {
            ready.countDown();
            if (!start.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting for concurrent checkout release");
            }
            return action.call();
        };
    }

    /**
     * Verifies simulated payment failure leaves the order in PAYMENT_PENDING and does not decrement stock.
     *
     * @throws Exception if MockMvc execution fails
     */
    @Test
    @DisplayName("should preserve stock on payment failure and allow a new payment attempt")
    void shouldPreserveStockAndPendingStatusOnFailedPayment() throws Exception {
        Long productId = createTestProduct(10, new BigDecimal("1000.00"));
        String token = registerAndLoginCustomer("buyer-fail-" + UUID.randomUUID() + "@example.com");
        addCartItem(token, productId, 2);

        MvcResult orderResult = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildOrderForm(productId, 2))))
                .andExpect(status().isCreated())
                .andReturn();

        Long orderId = readJson(orderResult).path("data").path("id").asLong();

        PaymentInitiateForm initiateForm = new PaymentInitiateForm();
        initiateForm.setOrderId(orderId);
        initiateForm.setPaymentMethod(PaymentMethod.UPI);
        initiateForm.setIdempotencyKey("fail-" + UUID.randomUUID());
        initiateForm.setUpiId("buyer@okaxis");

        MvcResult initResult = mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(initiateForm)))
                .andExpect(status().isCreated())
                .andReturn();

        String transactionId = readJson(initResult).path("data").path("transactionId").asText();

        PaymentVerifyForm failForm = new PaymentVerifyForm();
        failForm.setTransactionId(transactionId);
        failForm.setSimulateOutcome("FAILED");

        mockMvc.perform(post("/api/v1/payments/verify")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(failForm)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("FAILED"));

        mockMvc.perform(get("/api/v1/orders/{orderId}", orderId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAYMENT_PENDING"));

        mockMvc.perform(get("/api/v1/products/{productId}", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stockQuantity").value(10));
        mockMvc.perform(get("/api/v1/cart").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].quantity").value(2));
        assertReservationState(productId, orderId, 0, "RELEASED");

        PaymentInitiateForm retryForm = new PaymentInitiateForm();
        retryForm.setOrderId(orderId);
        retryForm.setPaymentMethod(PaymentMethod.UPI);
        retryForm.setIdempotencyKey("retry-" + UUID.randomUUID());
        retryForm.setUpiId("buyer@okaxis");
        MvcResult retryResult = mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(retryForm)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode retryPayment = readJson(retryResult).path("data");
        PaymentVerifyForm retryVerify = new PaymentVerifyForm();
        retryVerify.setTransactionId(retryPayment.path("transactionId").asText());
        retryVerify.setOtpCode(retryPayment.path("devOtpHint").asText());
        mockMvc.perform(post("/api/v1/payments/verify")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(retryVerify)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUCCEEDED"));

        assertReservationState(productId, orderId, 0, "CONSUMED");
        mockMvc.perform(get("/api/v1/products/{productId}", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stockQuantity").value(8));
    }

    @Test
    @DisplayName("should refuse payment settlement when an order line reservation is missing")
    void shouldRejectSettlementWhenReservationRowIsMissing() throws Exception {
        Long productId = createTestProduct(10, new BigDecimal("1000.00"));
        String token = registerAndLoginCustomer("buyer-reservation-gap-" + UUID.randomUUID() + "@example.com");
        MvcResult orderResult = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildOrderForm(productId, 1))))
                .andExpect(status().isCreated()).andReturn();
        Long orderId = readJson(orderResult).path("data").path("id").asLong();

        PaymentInitiateForm initiate = new PaymentInitiateForm();
        initiate.setOrderId(orderId);
        initiate.setPaymentMethod(PaymentMethod.UPI);
        initiate.setIdempotencyKey("missing-reservation-" + UUID.randomUUID());
        initiate.setUpiId("buyer@okaxis");
        JsonNode payment = readJson(mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(initiate)))
                .andExpect(status().isCreated()).andReturn()).path("data");

        Long orderItemId = jdbcTemplate.queryForObject(
                "SELECT order_item_id FROM inventory_reservations WHERE order_id = ?", Long.class, orderId);
        assertThat(jdbcTemplate.update("DELETE FROM inventory_reservations WHERE order_id = ?", orderId)).isEqualTo(1);

        PaymentVerifyForm verify = new PaymentVerifyForm();
        verify.setTransactionId(payment.path("transactionId").asText());
        verify.setOtpCode(payment.path("devOtpHint").asText());
        mockMvc.perform(post("/api/v1/payments/verify")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verify)))
                .andExpect(status().isInternalServerError());

        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM orders WHERE id = ?", String.class, orderId)).isEqualTo("PAYMENT_PENDING");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM payment_transactions WHERE transaction_id = ?", String.class,
                payment.path("transactionId").asText())).isEqualTo("OTP_REQUIRED");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT reserved_quantity FROM products WHERE id = ?", Integer.class, productId)).isEqualTo(1);

        LocalDateTime reservationExpiry = jdbcTemplate.queryForObject(
                "SELECT inventory_reservation_expires_at FROM orders WHERE id = ?", LocalDateTime.class, orderId);
        jdbcTemplate.update("""
                INSERT INTO inventory_reservations (order_id, order_item_id, product_id, quantity, status,
                    expires_at, version, created_at, updated_at)
                VALUES (?, ?, ?, 1, 'ACTIVE', ?, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, orderId, orderItemId, productId, Timestamp.valueOf(reservationExpiry));
        mockMvc.perform(post("/api/v1/orders/{orderId}/cancel", orderId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT reserved_quantity FROM products WHERE id = ?", Integer.class, productId)).isZero();
    }

    /**
     * Verifies initiating a second payment with a new idempotency key on an already confirmed order returns HTTP 409.
     *
     * @throws Exception if MockMvc execution fails
     */
    @Test
    @DisplayName("should reject duplicate payment initiation on an already paid or confirmed order with 409")
    void shouldRejectDoublePaymentOnCompletedOrder() throws Exception {
        Long productId = createTestProduct(10, new BigDecimal("1000.00"));
        String token = registerAndLoginCustomer("buyer-dup-" + UUID.randomUUID() + "@example.com");

        MvcResult orderResult = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildOrderForm(productId, 1))))
                .andExpect(status().isCreated())
                .andReturn();
        Long orderId = readJson(orderResult).path("data").path("id").asLong();

        PaymentInitiateForm codForm = new PaymentInitiateForm();
        codForm.setOrderId(orderId);
        codForm.setPaymentMethod(PaymentMethod.COD);
        codForm.setIdempotencyKey("first-" + UUID.randomUUID());

        mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(codForm)))
                .andExpect(status().isCreated());

        PaymentInitiateForm secondForm = new PaymentInitiateForm();
        secondForm.setOrderId(orderId);
        secondForm.setPaymentMethod(PaymentMethod.UPI);
        secondForm.setIdempotencyKey("second-" + UUID.randomUUID());
        secondForm.setUpiId("buyer@upi");

        mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(secondForm)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false));
    }

    /**
     * Verifies cancelling a DELIVERED order is rejected with HTTP 409 Conflict.
     *
     * @throws Exception if MockMvc execution fails
     */
    @Test
    @DisplayName("should return 409 Conflict when attempting to cancel a DELIVERED order")
    void shouldRejectCancellationOfDeliveredOrder() throws Exception {
        Long productId = createTestProduct(10, new BigDecimal("1000.00"));
        String token = registerAndLoginCustomer("buyer-deliv-" + UUID.randomUUID() + "@example.com");

        MvcResult orderResult = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildOrderForm(productId, 1))))
                .andExpect(status().isCreated())
                .andReturn();
        Long orderId = readJson(orderResult).path("data").path("id").asLong();

        PaymentInitiateForm codPayment = new PaymentInitiateForm();
        codPayment.setOrderId(orderId);
        codPayment.setPaymentMethod(PaymentMethod.COD);
        codPayment.setIdempotencyKey("delivered-cod-" + UUID.randomUUID());
        mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(codPayment)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("COLLECTION_PENDING"));

        String adminToken = loginWith2fa("admin@amazonmvp.com", "Admin@123");
        for (OrderStatus nextStatus : List.of(OrderStatus.SHIPPED, OrderStatus.DELIVERED)) {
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

        mockMvc.perform(post("/api/v1/orders/{orderId}/cancel", orderId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("should audit delivered COD collection and make retries safe")
    void shouldRecordCodCollectionIdempotentlyWithAdministratorAudit() throws Exception {
        Long productId = createTestProduct(10, new BigDecimal("1000.00"));
        String buyerToken = registerAndLoginCustomer("buyer-cod-audit-" + UUID.randomUUID() + "@example.com");
        MvcResult orderResult = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildOrderForm(productId, 1))))
                .andExpect(status().isCreated()).andReturn();
        Long orderId = readJson(orderResult).path("data").path("id").asLong();

        PaymentInitiateForm codForm = new PaymentInitiateForm();
        codForm.setOrderId(orderId);
        codForm.setPaymentMethod(PaymentMethod.COD);
        codForm.setIdempotencyKey("cod-audit-" + UUID.randomUUID());
        MvcResult paymentResult = mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(codForm)))
                .andExpect(status().isCreated()).andReturn();
        String transactionId = readJson(paymentResult).path("data").path("transactionId").asText();

        String adminToken = loginWith2fa("admin@amazonmvp.com", "Admin@123");
        mockMvc.perform(post("/api/v1/admin/orders/{orderId}/cod-collection", orderId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/v1/admin/orders/{orderId}/cod-collection", orderId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of("reference", "invalid@reference"))))
                .andExpect(status().isBadRequest());

        OrderStatusUpdateForm statusForm = new OrderStatusUpdateForm();
        for (OrderStatus next : List.of(OrderStatus.SHIPPED, OrderStatus.DELIVERED)) {
            statusForm.setStatus(next);
            statusForm.setNote("COD collection audit fixture");
            mockMvc.perform(patch("/api/v1/admin/orders/{orderId}/status", orderId)
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(statusForm)))
                    .andExpect(status().isOk());
        }

        MvcResult adminOrdersResult = mockMvc.perform(get("/api/v1/admin/orders")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andReturn();
        JsonNode adminOrders = readJson(adminOrdersResult).path("data").path("content");
        JsonNode summarizedOrder = null;
        for (JsonNode summary : adminOrders) {
            if (summary.path("id").asLong() == orderId) {
                summarizedOrder = summary;
                break;
            }
        }
        assertThat(summarizedOrder).isNotNull();
        assertThat(summarizedOrder.path("paymentMethod").asText()).isEqualTo("COD");
        assertThat(summarizedOrder.path("paymentStatus").asText()).isEqualTo("COLLECTION_PENDING");

        String reference = "POD-" + orderId + "/2026";
        String request = objectMapper.writeValueAsString(java.util.Map.of("reference", reference));
        mockMvc.perform(post("/api/v1/admin/orders/{orderId}/cod-collection", orderId)
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isForbidden());

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<MvcResult> collect = () -> {
            ready.countDown();
            if (!start.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting to start concurrent COD collection requests");
            }
            return mockMvc.perform(post("/api/v1/admin/orders/{orderId}/cod-collection", orderId)
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON).content(request))
                    .andReturn();
        };
        ExecutorService collectionExecutor = Executors.newFixedThreadPool(2);
        MvcResult collectionResult;
        try {
            Future<MvcResult> firstCollection = collectionExecutor.submit(collect);
            Future<MvcResult> secondCollection = collectionExecutor.submit(collect);
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            MvcResult first = firstCollection.get(30, TimeUnit.SECONDS);
            MvcResult second = secondCollection.get(30, TimeUnit.SECONDS);
            assertThat(List.of(first.getResponse().getStatus(), second.getResponse().getStatus()))
                    .containsExactlyInAnyOrder(201, 200);
            collectionResult = first.getResponse().getStatus() == 201 ? first : second;
        } finally {
            collectionExecutor.shutdownNow();
        }
        JsonNode collectionBody = readJson(collectionResult);
        assertThat(collectionBody.path("data").path("reference").asText()).isEqualTo(reference);
        assertThat(collectionBody.path("data").path("collectedByEmail").asText()).isEqualTo("admin@amazonmvp.com");
        assertThat(collectionBody.path("data").path("collectedAt").asText()).isNotBlank();
        assertThat(collectionBody.path("data").path("transactionId").asText()).isEqualTo(transactionId);

        mockMvc.perform(post("/api/v1/admin/orders/{orderId}/cod-collection", orderId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/admin/orders/{orderId}/cod-collection", orderId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of("reference", "DIFFERENT"))))
                .andExpect(status().isConflict());

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cod_collection_events WHERE payment_transaction_id = "
                        + "(SELECT id FROM payment_transactions WHERE transaction_id = ?)", Integer.class, transactionId))
                .isEqualTo(1);
        assertThat(paymentTransactionRepository.findByTransactionId(transactionId).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.COLLECTED);
    }

    @Test
    @DisplayName("should reject COD collection reconciliation for a delivered online payment")
    void shouldRejectCodCollectionForDeliveredOnlinePayment() throws Exception {
        Long productId = createTestProduct(10, new BigDecimal("1000.00"));
        String buyerToken = registerAndLoginCustomer("buyer-online-collection-" + UUID.randomUUID() + "@example.com");
        MvcResult orderResult = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildOrderForm(productId, 1))))
                .andExpect(status().isCreated()).andReturn();
        Long orderId = readJson(orderResult).path("data").path("id").asLong();

        PaymentInitiateForm onlineForm = new PaymentInitiateForm();
        onlineForm.setOrderId(orderId);
        onlineForm.setPaymentMethod(PaymentMethod.UPI);
        onlineForm.setIdempotencyKey("online-no-cod-" + UUID.randomUUID());
        onlineForm.setUpiId("buyer@okicici");
        MvcResult initiated = mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(onlineForm)))
                .andExpect(status().isCreated()).andReturn();
        JsonNode payment = readJson(initiated).path("data");
        PaymentVerifyForm verify = new PaymentVerifyForm();
        verify.setTransactionId(payment.path("transactionId").asText());
        verify.setOtpCode(payment.path("devOtpHint").asText());
        verify.setSimulateOutcome("SUCCESS");
        mockMvc.perform(post("/api/v1/payments/verify")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verify)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUCCEEDED"));

        String adminToken = loginWith2fa("admin@amazonmvp.com", "Admin@123");
        for (OrderStatus next : List.of(OrderStatus.CONFIRMED, OrderStatus.SHIPPED, OrderStatus.DELIVERED)) {
            OrderStatusUpdateForm statusForm = new OrderStatusUpdateForm();
            statusForm.setStatus(next);
            statusForm.setNote("Deliver paid online order");
            mockMvc.perform(patch("/api/v1/admin/orders/{orderId}/status", orderId)
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(statusForm)))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(post("/api/v1/admin/orders/{orderId}/cod-collection", orderId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isConflict());
    }

    /**
     * Verifies cross-user isolation (IDOR protection) across orders, invoices, and payment transactions.
     *
     * @throws Exception if MockMvc execution fails
     */
    @Test
    @DisplayName("should block User B from viewing User A order, PDF invoice, or payment transaction")
    void shouldPreventCrossUserAccessToOrdersInvoicesAndPayments() throws Exception {
        Long productId = createTestProduct(10, new BigDecimal("1000.00"));
        String userAToken = registerAndLoginCustomer("user-a-" + UUID.randomUUID() + "@example.com");
        String userBToken = registerAndLoginCustomer("user-b-" + UUID.randomUUID() + "@example.com");

        MvcResult orderResult = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildOrderForm(productId, 1))))
                .andExpect(status().isCreated())
                .andReturn();
        Long orderId = readJson(orderResult).path("data").path("id").asLong();

        PaymentInitiateForm codForm = new PaymentInitiateForm();
        codForm.setOrderId(orderId);
        codForm.setPaymentMethod(PaymentMethod.COD);
        codForm.setIdempotencyKey("idor-" + UUID.randomUUID());

        MvcResult paymentResult = mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(codForm)))
                .andExpect(status().isCreated())
                .andReturn();
        String transactionId = readJson(paymentResult).path("data").path("transactionId").asText();

        mockMvc.perform(get("/api/v1/orders/{orderId}", orderId)
                        .header("Authorization", "Bearer " + userBToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/invoices/{orderId}/pdf", orderId)
                        .header("Authorization", "Bearer " + userBToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/payments/{transactionId}", transactionId)
                        .header("Authorization", "Bearer " + userBToken))
                .andExpect(status().isForbidden());
    }

    /**
     * Creates an isolated catalog product via the admin endpoint for deterministic test assertions.
     *
     * @param stockQuantity initial stock count
     * @param price         unit price
     * @return created product identifier
     * @throws Exception if admin login or product creation fails
     */
    private Long createTestProduct(int stockQuantity, BigDecimal price) throws Exception {
        String adminToken = loginWith2fa("admin@amazonmvp.com", "Admin@123");

        ProductCreateForm createForm = new ProductCreateForm();
        createForm.setSku("INT-SKU-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        createForm.setTitle("Integration Noise-Cancelling Headphones");
        createForm.setBrand("AudioTest");
        createForm.setDescription("High-fidelity wireless headphones for integration testing");
        createForm.setPrice(price);
        BigDecimal suggestedMrp = price.add(new BigDecimal("499.00"));
        createForm.setMrp(suggestedMrp.precision() > 12 ? price : suggestedMrp);
        createForm.setStockQuantity(stockQuantity);
        createForm.setHsnCode("85183000");
        createForm.setCategoryId(1L);
        createForm.setIsPrimeEligible(true);

        MvcResult result = mockMvc.perform(post("/api/v1/admin/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createForm)))
                .andExpect(status().isCreated())
                .andReturn();

        return readJson(result).path("data").path("id").asLong();
    }

    /**
     * Asserts the current stock quantity of a product via the public catalog endpoint.
     *
     * @param productId     product identifier
     * @param expectedStock expected remaining stock quantity
     * @throws Exception if product lookup fails
     */
    private void assertProductStock(Long productId, int expectedStock) throws Exception {
        mockMvc.perform(get("/api/v1/products/{productId}", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stockQuantity").value(expectedStock));
    }

    /**
     * Registers a new customer account, completes 2FA OTP verification, and returns the bearer access token.
     *
     * @param email unique customer email
     * @return JWT access token
     * @throws Exception if authentication requests fail
     */
    private String registerAndLoginCustomer(String email) throws Exception {
        SignUpForm signUpForm = new SignUpForm();
        signUpForm.setFullName("Integration Customer");
        signUpForm.setEmail(email);
        signUpForm.setPassword("SecurePass123!");
        signUpForm.setDpdpConsent(true);
        signUpForm.setPhone("+919876543210");

        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(signUpForm)))
                .andExpect(status().isCreated());

        return loginWith2fa(email, "SecurePass123!");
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

    /** Verifies order endpoint validation rejects empty item lists and invalid nested order-line values. */
    @Test
    @DisplayName("should reject invalid checkout item payloads")
    void shouldRejectInvalidOrderItemPayloads() throws Exception {
        String token = registerAndLoginCustomer("order-validation-" + UUID.randomUUID() + "@example.com");
        Long productId = createTestProduct(10, new BigDecimal("1000.00"));

        OrderCreateForm emptyItems = buildOrderForm(productId, 1);
        emptyItems.setItems(List.of());
        assertInvalidOrder(token, emptyItems);
        assertInvalidOrder(token, buildOrderForm(productId, 0));
        assertInvalidOrder(token, buildOrderForm(productId, 21));
        assertInvalidOrder(token, buildOrderForm(null, 1));
        OrderCreateForm nullQuantity = buildOrderForm(productId, 1);
        nullQuantity.getItems().getFirst().setQuantity(null);
        assertInvalidOrder(token, nullQuantity);
        OrderCreateForm nullLine = buildOrderForm(productId, 1);
        nullLine.setItems(java.util.Collections.singletonList(null));
        assertInvalidOrder(token, nullLine);
        assertInvalidOrder(token, buildOrderForm(0L, 1));

        OrderCreateForm invalidPhone = buildOrderForm(productId, 1);
        invalidPhone.setShippingPhone("123 4567");
        assertInvalidOrder(token, invalidPhone);

        for (String invalidPin : List.of("56001", "056001", "56A001", "5600010")) {
            OrderCreateForm invalidPostalCode = buildOrderForm(productId, 1);
            invalidPostalCode.setShippingPostalCode(invalidPin);
            assertInvalidOrder(token, invalidPostalCode);
        }

        OrderCreateForm excessiveLines = buildOrderForm(productId, 1);
        OrderCreateForm.OrderItemForm item = excessiveLines.getItems().getFirst();
        excessiveLines.setItems(java.util.Collections.nCopies(101, item));
        assertInvalidOrder(token, excessiveLines);
    }

    @Test
    @DisplayName("should reject each missing or blank required checkout address field")
    void shouldRejectMissingAndBlankCheckoutAddressFields() throws Exception {
        String token = registerAndLoginCustomer("checkout-address-required-" + UUID.randomUUID() + "@example.com");
        Long productId = createTestProduct(2, new BigDecimal("100.00"));
        List<String> requiredFields = List.of("shippingFullName", "shippingPhone", "shippingLine1",
                "shippingCity", "shippingState", "shippingPostalCode", "shippingCountry");

        for (String field : requiredFields) {
            OrderCreateForm missing = buildOrderForm(productId, 1);
            setCheckoutTextField(missing, field, null);
            assertInvalidOrder(token, missing);

            OrderCreateForm blank = buildOrderForm(productId, 1);
            setCheckoutTextField(blank, field, " ");
            assertInvalidOrder(token, blank);
        }

        OrderCreateForm unknownState = buildOrderForm(productId, 1);
        unknownState.setShippingState("Unknown State");
        assertInvalidOrder(token, unknownState);
        OrderCreateForm unsupportedCountry = buildOrderForm(productId, 1);
        unsupportedCountry.setShippingCountry("United States");
        assertInvalidOrder(token, unsupportedCountry);
    }

    @Test
    @DisplayName("should accept maximum checkout address lengths and the supported phone boundaries")
    void shouldAcceptCheckoutAddressBoundaries() throws Exception {
        String token = registerAndLoginCustomer("checkout-address-max-" + UUID.randomUUID() + "@example.com");
        Long productId = createTestProduct(3, new BigDecimal("100.00"));
        OrderCreateForm maxLengthAddress = buildOrderForm(productId, 1);
        maxLengthAddress.setShippingFullName("N".repeat(100));
        maxLengthAddress.setShippingPhone("+123456789012345");
        maxLengthAddress.setShippingLine1("A".repeat(255));
        maxLengthAddress.setShippingLine2("B".repeat(255));
        maxLengthAddress.setShippingCity("C".repeat(100));
        maxLengthAddress.setShippingState("Karnataka");
        maxLengthAddress.setShippingPostalCode("560001");
        maxLengthAddress.setShippingCountry("India");
        maxLengthAddress.setDeliveryNotes("D".repeat(500));
        mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(maxLengthAddress)))
                .andExpect(status().isCreated());

        OrderCreateForm minimumPhone = buildOrderForm(productId, 1);
        minimumPhone.setShippingPhone("1234567");
        mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(minimumPhone)))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("should reject checkout address values exceeding each declared text limit")
    void shouldRejectOversizedCheckoutAddressFields() throws Exception {
        String token = registerAndLoginCustomer("checkout-address-length-" + UUID.randomUUID() + "@example.com");
        Long productId = createTestProduct(1, new BigDecimal("100.00"));
        for (String[] fieldAndMaxLength : List.of(
                new String[]{"shippingFullName", "100"}, new String[]{"shippingPhone", "20"},
                new String[]{"shippingLine1", "255"}, new String[]{"shippingLine2", "255"},
                new String[]{"shippingCity", "100"}, new String[]{"shippingState", "100"},
                new String[]{"shippingPostalCode", "6"}, new String[]{"shippingCountry", "100"},
                new String[]{"deliveryNotes", "500"})) {
            OrderCreateForm oversized = buildOrderForm(productId, 1);
            int max = Integer.parseInt(fieldAndMaxLength[1]);
            setCheckoutTextField(oversized, fieldAndMaxLength[0], "X".repeat(max + 1));
            assertInvalidOrder(token, oversized);
        }
    }

    private void setCheckoutTextField(OrderCreateForm form, String field, String value) {
        switch (field) {
            case "shippingFullName" -> form.setShippingFullName(value);
            case "shippingPhone" -> form.setShippingPhone(value);
            case "shippingLine1" -> form.setShippingLine1(value);
            case "shippingLine2" -> form.setShippingLine2(value);
            case "shippingCity" -> form.setShippingCity(value);
            case "shippingState" -> form.setShippingState(value);
            case "shippingPostalCode" -> form.setShippingPostalCode(value);
            case "shippingCountry" -> form.setShippingCountry(value);
            case "deliveryNotes" -> form.setDeliveryNotes(value);
            default -> throw new IllegalArgumentException("Unknown checkout field: " + field);
        }
    }

    @Test
    @DisplayName("should persist derived checkout totals beyond catalog unit price precision")
    void shouldPersistLargeDerivedCheckoutTotals() throws Exception {
        BigDecimal maxCatalogPrice = new BigDecimal("9999999999.99");
        Long productId = createTestProduct(20, maxCatalogPrice);
        String token = registerAndLoginCustomer("large-total-" + UUID.randomUUID() + "@example.com");

        MvcResult result = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildOrderForm(productId, 20))))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode createdOrder = readJson(result).path("data");
        assertThat(createdOrder.path("subtotal").decimalValue()).isEqualByComparingTo("199999999999.80");
        assertThat(createdOrder.path("grandTotal").decimalValue()).isEqualByComparingTo("235999999999.76");
        Long orderId = createdOrder.path("id").asLong();
        BigDecimal persistedTotal = jdbcTemplate.queryForObject(
                "SELECT grand_total FROM orders WHERE id = ?", BigDecimal.class, orderId);
        assertThat(persistedTotal).isEqualByComparingTo("235999999999.76");
    }

    @Test
    @DisplayName("should reject payment details that do not match the selected method")
    void shouldRejectInvalidPaymentInstrumentDetails() throws Exception {
        Long productId = createTestProduct(10, new BigDecimal("1000.00"));
        String token = registerAndLoginCustomer("pay-instrument-" + UUID.randomUUID() + "@example.com");
        MvcResult orderResult = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildOrderForm(productId, 1))))
                .andExpect(status().isCreated())
                .andReturn();

        PaymentInitiateForm invalidUpi = new PaymentInitiateForm();
        invalidUpi.setOrderId(readJson(orderResult).path("data").path("id").asLong());
        invalidUpi.setPaymentMethod(PaymentMethod.UPI);
        invalidUpi.setIdempotencyKey("invalid-upi-" + UUID.randomUUID());
        invalidUpi.setUpiId("not-an-upi-address");

        mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidUpi)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("should reject invalid payment initiation fields and per-method instruments")
    void shouldRejectPaymentInitiationValidationFailures() throws Exception {
        String token = registerAndLoginCustomer("payment-validation-" + UUID.randomUUID() + "@example.com");
        List<PaymentInitiateForm> invalidForms = new java.util.ArrayList<>();
        PaymentInitiateForm missingOrder = validPaymentInitiation();
        missingOrder.setOrderId(null);
        invalidForms.add(missingOrder);
        PaymentInitiateForm nonpositiveOrder = validPaymentInitiation();
        nonpositiveOrder.setOrderId(0L);
        invalidForms.add(nonpositiveOrder);
        PaymentInitiateForm missingMethod = validPaymentInitiation();
        missingMethod.setPaymentMethod(null);
        invalidForms.add(missingMethod);
        PaymentInitiateForm missingKey = validPaymentInitiation();
        missingKey.setIdempotencyKey(null);
        invalidForms.add(missingKey);
        PaymentInitiateForm blankKey = validPaymentInitiation();
        blankKey.setIdempotencyKey(" ");
        invalidForms.add(blankKey);
        PaymentInitiateForm oversizedKey = validPaymentInitiation();
        oversizedKey.setIdempotencyKey("K".repeat(101));
        invalidForms.add(oversizedKey);
        PaymentInitiateForm malformedKey = validPaymentInitiation();
        malformedKey.setIdempotencyKey("invalid key");
        invalidForms.add(malformedKey);
        PaymentInitiateForm missingCardDigits = validPaymentInitiation();
        missingCardDigits.setPaymentMethod(PaymentMethod.CARD);
        missingCardDigits.setUpiId(null);
        invalidForms.add(missingCardDigits);
        PaymentInitiateForm malformedCardDigits = validPaymentInitiation();
        malformedCardDigits.setPaymentMethod(PaymentMethod.CARD);
        malformedCardDigits.setCardLast4("42A2");
        invalidForms.add(malformedCardDigits);
        PaymentInitiateForm malformedCardNetwork = validPaymentInitiation();
        malformedCardNetwork.setPaymentMethod(PaymentMethod.CARD);
        malformedCardNetwork.setCardLast4("4242");
        malformedCardNetwork.setCardNetwork("VISA/INVALID");
        invalidForms.add(malformedCardNetwork);
        PaymentInitiateForm oversizedCardNetwork = validPaymentInitiation();
        oversizedCardNetwork.setPaymentMethod(PaymentMethod.CARD);
        oversizedCardNetwork.setCardLast4("4242");
        oversizedCardNetwork.setCardNetwork("N".repeat(31));
        invalidForms.add(oversizedCardNetwork);
        PaymentInitiateForm blankCardNetwork = validPaymentInitiation();
        blankCardNetwork.setPaymentMethod(PaymentMethod.CARD);
        blankCardNetwork.setCardLast4("4242");
        blankCardNetwork.setCardNetwork(" ");
        invalidForms.add(blankCardNetwork);
        PaymentInitiateForm oversizedUpi = validPaymentInitiation();
        oversizedUpi.setUpiId("u".repeat(50) + "@" + "d".repeat(50));
        invalidForms.add(oversizedUpi);
        PaymentInitiateForm malformedNetBanking = validPaymentInitiation();
        malformedNetBanking.setPaymentMethod(PaymentMethod.NET_BANKING);
        malformedNetBanking.setBankCode("BANK/CODE");
        invalidForms.add(malformedNetBanking);
        PaymentInitiateForm oversizedBankCode = validPaymentInitiation();
        oversizedBankCode.setPaymentMethod(PaymentMethod.NET_BANKING);
        oversizedBankCode.setBankCode("B".repeat(31));
        invalidForms.add(oversizedBankCode);

        for (PaymentInitiateForm invalid : invalidForms) {
            mockMvc.perform(post("/api/v1/payments/initiate")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(invalid)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false));
        }
    }

    @Test
    @DisplayName("should accept card, UPI, and net banking instruments at their supported length limits")
    void shouldAcceptPaymentInstrumentBoundaries() throws Exception {
        Long productId = createTestProduct(5, new BigDecimal("100.00"));
        String token = registerAndLoginCustomer("payment-instrument-max-" + UUID.randomUUID() + "@example.com");

        PaymentInitiateForm card = initiatePaymentForNewOrder(token, productId, PaymentMethod.CARD);
        card.setCardLast4("4242");
        card.setCardNetwork("N".repeat(30));
        assertPaymentInitiationAccepted(token, card, PaymentMethod.CARD);

        PaymentInitiateForm upi = initiatePaymentForNewOrder(token, productId, PaymentMethod.UPI);
        upi.setUpiId("u".repeat(50) + "@" + "d".repeat(49));
        assertPaymentInitiationAccepted(token, upi, PaymentMethod.UPI);

        PaymentInitiateForm netBanking = initiatePaymentForNewOrder(token, productId, PaymentMethod.NET_BANKING);
        netBanking.setBankCode("B".repeat(30));
        assertPaymentInitiationAccepted(token, netBanking, PaymentMethod.NET_BANKING);
    }

    private PaymentInitiateForm initiatePaymentForNewOrder(String token, Long productId, PaymentMethod method)
            throws Exception {
        MvcResult orderResult = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildOrderForm(productId, 1))))
                .andExpect(status().isCreated())
                .andReturn();
        PaymentInitiateForm form = new PaymentInitiateForm();
        form.setOrderId(readJson(orderResult).path("data").path("id").asLong());
        form.setPaymentMethod(method);
        form.setIdempotencyKey("instrument-boundary-" + UUID.randomUUID());
        return form;
    }

    private void assertPaymentInitiationAccepted(String token, PaymentInitiateForm form, PaymentMethod method)
            throws Exception {
        mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.paymentMethod").value(method.name()))
                .andExpect(jsonPath("$.data.requiresOtp").value(true));
    }

    @Test
    @DisplayName("should reject malformed payment verification identifiers, OTPs, and outcomes")
    void shouldRejectPaymentVerificationValidationFailures() throws Exception {
        String token = registerAndLoginCustomer("payment-verify-validation-" + UUID.randomUUID() + "@example.com");
        List<PaymentVerifyForm> invalidForms = new java.util.ArrayList<>();
        PaymentVerifyForm missingTransaction = validPaymentVerification();
        missingTransaction.setTransactionId(null);
        invalidForms.add(missingTransaction);
        PaymentVerifyForm blankTransaction = validPaymentVerification();
        blankTransaction.setTransactionId(" ");
        invalidForms.add(blankTransaction);
        PaymentVerifyForm longTransaction = validPaymentVerification();
        longTransaction.setTransactionId("T".repeat(65));
        invalidForms.add(longTransaction);
        PaymentVerifyForm shortOtp = validPaymentVerification();
        shortOtp.setOtpCode("12345");
        invalidForms.add(shortOtp);
        PaymentVerifyForm nonNumericOtp = validPaymentVerification();
        nonNumericOtp.setOtpCode("12A456");
        invalidForms.add(nonNumericOtp);
        PaymentVerifyForm unsupportedOutcome = validPaymentVerification();
        unsupportedOutcome.setSimulateOutcome("PENDING");
        invalidForms.add(unsupportedOutcome);
        PaymentVerifyForm lowercaseOutcome = validPaymentVerification();
        lowercaseOutcome.setSimulateOutcome("success");
        invalidForms.add(lowercaseOutcome);

        for (PaymentVerifyForm invalid : invalidForms) {
            mockMvc.perform(post("/api/v1/payments/verify")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(invalid)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false));
        }
    }

    private PaymentInitiateForm validPaymentInitiation() {
        PaymentInitiateForm form = new PaymentInitiateForm();
        form.setOrderId(1L);
        form.setPaymentMethod(PaymentMethod.UPI);
        form.setIdempotencyKey("validation-" + UUID.randomUUID());
        form.setUpiId("buyer@example.com");
        return form;
    }

    private PaymentVerifyForm validPaymentVerification() {
        PaymentVerifyForm form = new PaymentVerifyForm();
        form.setTransactionId("TXN-123ABC");
        form.setOtpCode("123456");
        form.setSimulateOutcome("SUCCESS");
        return form;
    }

    private void assertInvalidOrder(String token, OrderCreateForm form) throws Exception {
        mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isBadRequest());
    }

    /** Verifies payment OTP failures persist, lock after three attempts, and a correct code cannot unlock it. */
    @Test
    @DisplayName("should lock payment OTP after three failed attempts")
    void shouldLockPaymentOtpAfterThreeFailures() throws Exception {
        Long productId = createTestProduct(10, new BigDecimal("1000.00"));
        String token = registerAndLoginCustomer("payment-otp-lock-" + UUID.randomUUID() + "@example.com");
        MvcResult orderResult = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildOrderForm(productId, 1))))
                .andExpect(status().isCreated())
                .andReturn();

        PaymentInitiateForm initiateForm = new PaymentInitiateForm();
        initiateForm.setOrderId(readJson(orderResult).path("data").path("id").asLong());
        initiateForm.setPaymentMethod(PaymentMethod.UPI);
        initiateForm.setIdempotencyKey("payment-otp-lock-" + UUID.randomUUID());
        initiateForm.setUpiId("customer@okicici");
        MvcResult initiated = mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(initiateForm)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode payment = readJson(initiated).path("data");
        String transactionId = payment.path("transactionId").asText();
        String validOtp = payment.path("devOtpHint").asText();
        String invalidOtp = "000000".equals(validOtp) ? "999999" : "000000";
        PaymentVerifyForm verifyForm = new PaymentVerifyForm();
        verifyForm.setTransactionId(transactionId);
        verifyForm.setOtpCode(invalidOtp);

        mockMvc.perform(post("/api/v1/payments/verify").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(verifyForm)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/payments/verify").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(verifyForm)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/payments/verify").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(verifyForm)))
                .andExpect(status().isUnauthorized());

        verifyForm.setOtpCode(validOtp);
        mockMvc.perform(post("/api/v1/payments/verify").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(verifyForm)))
                .andExpect(status().isConflict());
        assertProductStock(productId, 10);
        assertReservationState(productId, initiateForm.getOrderId(), 0, "RELEASED");
    }

    /** Verifies a correct payment OTP is rejected after its persisted expiry timestamp. */
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @DisplayName("should reject expired payment OTP without changing order inventory")
    void shouldRejectExpiredPaymentOtp() throws Exception {
        Long productId = createTestProduct(10, new BigDecimal("1000.00"));
        String token = registerAndLoginCustomer("payment-otp-expired-" + UUID.randomUUID() + "@example.com");
        MvcResult orderResult = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildOrderForm(productId, 1))))
                .andExpect(status().isCreated())
                .andReturn();

        PaymentInitiateForm initiateForm = new PaymentInitiateForm();
        initiateForm.setOrderId(readJson(orderResult).path("data").path("id").asLong());
        initiateForm.setPaymentMethod(PaymentMethod.UPI);
        initiateForm.setIdempotencyKey("payment-otp-expired-" + UUID.randomUUID());
        initiateForm.setUpiId("customer@okicici");
        MvcResult initiated = mockMvc.perform(post("/api/v1/payments/initiate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(initiateForm)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode payment = readJson(initiated).path("data");
        String transactionId = payment.path("transactionId").asText();
        int updated = jdbcTemplate.update("UPDATE payment_transactions SET otp_expires_at = ? WHERE transaction_id = ?",
                Timestamp.valueOf(LocalDateTime.now().minusMinutes(1)), transactionId);
        assertThat(updated).isEqualTo(1);
        entityManager.clear();

        PaymentVerifyForm verifyForm = new PaymentVerifyForm();
        verifyForm.setTransactionId(transactionId);
        verifyForm.setOtpCode(payment.path("devOtpHint").asText());
        mockMvc.perform(post("/api/v1/payments/verify")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyForm)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/products/{productId}", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stockQuantity").value(10));
        mockMvc.perform(get("/api/v1/orders/{orderId}", initiateForm.getOrderId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAYMENT_PENDING"));
    }

    /**
     * Builds a valid OrderCreateForm targeting the given product and quantity.
     *
     * @param productId target product identifier
     * @param quantity  requested quantity
     * @return populated OrderCreateForm
     */
    private OrderCreateForm buildOrderForm(Long productId, int quantity) {
        OrderCreateForm.OrderItemForm item = new OrderCreateForm.OrderItemForm();
        item.setProductId(productId);
        item.setQuantity(quantity);

        OrderCreateForm form = new OrderCreateForm();
        form.setShippingFullName("Aarav Sharma");
        form.setShippingPhone("+919876543210");
        form.setShippingLine1("42 Residency Road");
        form.setShippingLine2("Indiranagar");
        form.setShippingCity("Bengaluru");
        form.setShippingState("Karnataka");
        form.setShippingPostalCode("560038");
        form.setShippingCountry("India");
        form.setItems(List.of(item));
        return form;
    }

    private void addCartItem(String token, Long productId, int quantity) throws Exception {
        CartAddForm form = new CartAddForm();
        form.setProductId(productId);
        form.setQuantity(quantity);
        mockMvc.perform(post("/api/v1/cart/items")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isCreated());
    }

    private void assertReservationState(Long productId, Long orderId, int expectedReserved, String expectedStatus) {
        assertThat(jdbcTemplate.queryForObject(
                "SELECT reserved_quantity FROM products WHERE id = ?", Integer.class, productId))
                .isEqualTo(expectedReserved);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM inventory_reservations WHERE order_id = ? AND product_id = ?",
                String.class, orderId, productId)).isEqualTo(expectedStatus);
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
