package com.amazon.mvp.enums;

/** Lifecycle of an encrypted OTP delivery outbox record. */
public enum OtpDeliveryStatus {
    PENDING,
    PROCESSING,
    DELIVERED,
    EXPIRED,
    FAILED
}
