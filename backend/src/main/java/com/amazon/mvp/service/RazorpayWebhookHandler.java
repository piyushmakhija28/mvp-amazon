package com.amazon.mvp.service;

/** Application boundary for accepting signed Razorpay webhook deliveries. */
public interface RazorpayWebhookHandler {

    void accept(String eventId, String signature, byte[] rawBody);
}
