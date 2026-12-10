package com.amazon.mvp.enums;

/** Persisted challenge family used to reject stale OTP messages before SMTP delivery. */
public enum OtpDeliveryReferenceType {
    TWO_FACTOR_CHALLENGE,
    PAYMENT_TRANSACTION
}
