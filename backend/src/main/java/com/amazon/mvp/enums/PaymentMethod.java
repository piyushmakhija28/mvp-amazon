package com.amazon.mvp.enums;

/**
 * Supported payment instruments for the simulated payment gateway.
 */
public enum PaymentMethod {

    /**
     * Credit or debit card payment requiring OTP verification.
     */
    CARD("Card"),

    /**
     * Unified Payments Interface requiring OTP verification.
     */
    UPI("UPI"),

    /**
     * Internet banking payment requiring OTP verification.
     */
    NET_BANKING("Net Banking"),

    /**
     * Cash on Delivery confirmed immediately without OTP.
     */
    COD("Cash on Delivery");

    private final String displayName;

    PaymentMethod(String displayName) {
        this.displayName = displayName;
    }

    /**
     * Returns the human-readable display name for this payment method.
     *
     * @return display name
     */
    public String getDisplayName() {
        return displayName;
    }

    /**
     * Indicates whether this payment method requires OTP verification.
     *
     * @return true for online payment methods, false for COD
     */
    public boolean requiresOtp() {
        return this != COD;
    }
}
