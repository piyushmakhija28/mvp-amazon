package com.amazon.mvp.service.impl;

import com.amazon.mvp.service.RazorpayGateway;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Keeps the provider boundary present while the full simulator remains the default payment mode. */
@Component
@ConditionalOnProperty(prefix = "app.payment.razorpay", name = "enabled", havingValue = "false", matchIfMissing = true)
class DisabledRazorpayGateway implements RazorpayGateway {

    private IllegalStateException disabled() {
        return new IllegalStateException("Razorpay mode is disabled");
    }

    @Override
    public String createOrder(String receipt, long amountMinor, String currency, Map<String, String> notes) {
        throw disabled();
    }

    @Override
    public ProviderPayment fetchPayment(String paymentId) {
        throw disabled();
    }

    @Override
    public ProviderPayment capturePayment(String paymentId, long amountMinor, String currency) {
        throw disabled();
    }

    @Override
    public ProviderRefund refundPayment(String paymentId, long amountMinor, String currency, String idempotencyKey) {
        throw disabled();
    }

    @Override
    public boolean verifyCheckoutSignature(String providerOrderId, String paymentId, String signature) {
        return false;
    }

    @Override
    public boolean verifyWebhookSignature(byte[] rawBody, String signature) {
        return false;
    }
}
