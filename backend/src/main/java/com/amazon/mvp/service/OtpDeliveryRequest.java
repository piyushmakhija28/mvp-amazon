package com.amazon.mvp.service;

import com.amazon.mvp.enums.OtpDeliveryReferenceType;

/** Short-lived OTP delivery command bound to the persisted challenge version. */
public record OtpDeliveryRequest(
        String recipient,
        String purpose,
        String code,
        long expiresInSeconds,
        OtpDeliveryReferenceType referenceType,
        String referenceId,
        String expectedCodeHash) {}
