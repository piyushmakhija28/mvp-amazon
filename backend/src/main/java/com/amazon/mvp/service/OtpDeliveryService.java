package com.amazon.mvp.service;

/** Queues a one-time verification code for durable delivery without returning it to production clients. */
public interface OtpDeliveryService {

    /**
     * Atomically records a short-lived code and the challenge state it belongs to.
     *
     * @param request delivery request and current challenge identity
     */
    void send(OtpDeliveryRequest request);
}
