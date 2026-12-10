package com.amazon.mvp.service.impl;

import com.amazon.mvp.entity.RazorpayWebhookEvent;
import com.amazon.mvp.exception.BadRequestException;
import com.amazon.mvp.exception.UnauthorizedException;
import com.amazon.mvp.repository.RazorpayWebhookEventRepository;
import com.amazon.mvp.service.PaymentServices;
import com.amazon.mvp.service.RazorpayGateway;
import com.amazon.mvp.service.RazorpayWebhookHandler;
import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Verifies raw Razorpay webhook bytes and applies supported payment events exactly once. */
@Service
class RazorpayWebhookService implements RazorpayWebhookHandler {

    private final RazorpayGateway gateway;
    private final PaymentServices paymentServices;
    private final RazorpayWebhookEventRepository eventRepository;
    private final ObjectMapper objectMapper;
    private final boolean enabled;

    RazorpayWebhookService(
            RazorpayGateway gateway,
            PaymentServices paymentServices,
            RazorpayWebhookEventRepository eventRepository,
            ObjectMapper objectMapper,
            @Value("${app.payment.razorpay.enabled:false}") boolean enabled) {
        this.gateway = gateway;
        this.paymentServices = paymentServices;
        this.eventRepository = eventRepository;
        this.objectMapper = objectMapper;
        this.enabled = enabled;
    }

    @Override
    @Transactional
    public void accept(String eventId, String signature, byte[] rawBody) {
        if (!enabled) {
            throw new BadRequestException("Razorpay payment mode is disabled");
        }
        if (eventId == null || eventId.isBlank() || eventId.length() > 128) {
            throw new BadRequestException("Razorpay event ID is required");
        }
        if (rawBody == null || rawBody.length == 0 || rawBody.length > 1_048_576) {
            throw new BadRequestException("Razorpay webhook body is missing or too large");
        }
        if (!gateway.verifyWebhookSignature(rawBody, signature)) {
            throw new UnauthorizedException("Razorpay webhook signature is invalid");
        }
        if (eventRepository.existsById(eventId)) {
            return;
        }

        JsonNode root;
        try {
            root = objectMapper.readTree(rawBody);
        } catch (RuntimeException exception) {
            throw new BadRequestException("Razorpay webhook payload is invalid JSON");
        }
        String eventType = text(root, "event");
        if (eventType == null || eventType.length() > 64) {
            throw new BadRequestException("Razorpay webhook event type is missing or invalid");
        }

        RazorpayWebhookEvent event = eventRepository.saveAndFlush(
                new RazorpayWebhookEvent(eventId, eventType, LocalDateTime.now()));
        if (eventType.equals("payment.captured") || eventType.equals("payment.failed")) {
            JsonNode payment = root.path("payload").path("payment").path("entity");
            RazorpayGateway.ProviderPayment providerPayment = new RazorpayGateway.ProviderPayment(
                    text(payment, "id"), text(payment, "order_id"),
                    payment.path("amount").asLong(-1), text(payment, "currency"),
                    text(payment, "status"), payment.path("captured").asBoolean(false));
            if (providerPayment.id() == null || providerPayment.orderId() == null
                    || providerPayment.amountMinor() < 0 || providerPayment.currency() == null
                    || providerPayment.status() == null) {
                throw new BadRequestException("Razorpay payment event is missing required payment fields");
            }
            paymentServices.applyRazorpayWebhook(eventType, providerPayment);
        } else if (eventType.equals("refund.processed") || eventType.equals("refund.failed")) {
            JsonNode refund = root.path("payload").path("refund").path("entity");
            RazorpayGateway.ProviderRefund providerRefund = new RazorpayGateway.ProviderRefund(
                    text(refund, "id"), text(refund, "payment_id"), refund.path("amount").asLong(-1),
                    text(refund, "currency"), text(refund, "status"));
            if (providerRefund.id() == null || providerRefund.paymentId() == null
                    || providerRefund.amountMinor() < 0 || providerRefund.currency() == null
                    || providerRefund.status() == null) {
                throw new BadRequestException("Razorpay refund event is missing required refund fields");
            }
            paymentServices.applyRazorpayRefundWebhook(eventType, providerRefund);
        }
        event.setProcessedAt(LocalDateTime.now());
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? null : value.asText();
    }
}
