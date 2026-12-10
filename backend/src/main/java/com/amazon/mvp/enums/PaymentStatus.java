package com.amazon.mvp.enums;

/**
 * Lifecycle states of a payment transaction across simulator and external-provider modes.
 */
public enum PaymentStatus {

    /**
     * Payment transaction record created.
     */
    INITIATED("Initiated"),

    /**
     * Payment awaiting 6-digit OTP verification.
     */
    OTP_REQUIRED("OTP Required"),

    /**
     * Payment completed successfully. Terminal state.
     */
    SUCCEEDED("Succeeded"),

    /**
     * Payment failed or was declined. Terminal state.
     */
    FAILED("Failed"),

    /** Full simulated refund has been accepted for processing after an eligible online-payment cancellation. */
    REFUND_INITIATED("Refund Initiated"),
    /** Provider confirms a refund reached its final processed state. */
    REFUNDED("Refunded"),
    /** Provider reports funds captured but local fulfillment could not be safely reconciled. */
    RECONCILIATION("Reconciliation Required"),
    /** Cash-on-delivery has been accepted for fulfillment but not collected yet. */
    COLLECTION_PENDING("Collection Pending"),
    /** Delivered cash-on-delivery funds were recorded as collected by an administrator. */
    COLLECTED("Collected"),
    /** Uncollected payment attempt was voided because its order was cancelled. */
    CANCELLED("Cancelled");

    private final String displayName;

    PaymentStatus(String displayName) {
        this.displayName = displayName;
    }

    /**
     * Returns the human-readable display name for this payment status.
     *
     * @return display name
     */
    public String getDisplayName() {
        return displayName;
    }

    /**
     * Indicates whether this payment status is terminal and cannot be modified.
     *
     * @return true when payment processing reached a final or awaiting-collection state
     */
    public boolean isTerminal() {
        return this == SUCCEEDED || this == FAILED || this == REFUND_INITIATED || this == REFUNDED
                || this == RECONCILIATION
                || this == COLLECTION_PENDING || this == COLLECTED || this == CANCELLED;
    }
}
