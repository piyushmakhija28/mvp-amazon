package com.amazon.mvp.service;

import java.util.Map;

/** Narrow boundary around Razorpay network operations and signature verification. */
public interface RazorpayGateway {

    String createOrder(String receipt, long amountMinor, String currency, Map<String, String> notes);

    ProviderPayment fetchPayment(String paymentId);

    ProviderPayment capturePayment(String paymentId, long amountMinor, String currency);

    ProviderRefund refundPayment(String paymentId, long amountMinor, String currency, String idempotencyKey);

    boolean verifyCheckoutSignature(String providerOrderId, String paymentId, String signature);

    boolean verifyWebhookSignature(byte[] rawBody, String signature);

    record ProviderPayment(
            String id,
            String orderId,
            long amountMinor,
            String currency,
            String status,
            boolean captured) {}

    record ProviderRefund(String id, String paymentId, long amountMinor, String currency, String status) {}
}
