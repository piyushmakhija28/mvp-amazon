package com.amazon.mvp.enums;

/**
 * Lifecycle statuses for a customer order.
 */
public enum OrderStatus {

    /**
     * Order placed prior to payment initiation.
     */
    PLACED("Placed"),

    /**
     * Order awaiting payment gateway confirmation.
     */
    PAYMENT_PENDING("Payment Pending"),

    /**
     * Online payment verified and captured.
     */
    PAID("Paid"),

    /**
     * Order confirmed for fulfillment (including Cash on Delivery).
     */
    CONFIRMED("Confirmed"),

    /**
     * Order dispatched for delivery.
     */
    SHIPPED("Shipped"),

    /**
     * Order delivered to the customer. Terminal state.
     */
    DELIVERED("Delivered"),

    /**
     * Order cancelled before shipment. Terminal state.
     */
    CANCELLED("Cancelled");

    private final String displayName;

    OrderStatus(String displayName) {
        this.displayName = displayName;
    }

    /**
     * Returns the human-readable display name for this order status.
     *
     * @return display name
     */
    public String getDisplayName() {
        return displayName;
    }

    /**
     * Indicates whether this status is terminal and disallows further transitions.
     *
     * @return true when DELIVERED or CANCELLED
     */
    public boolean isTerminal() {
        return this == DELIVERED || this == CANCELLED;
    }

    /**
     * Indicates whether inventory has been deducted for an order in this status.
     *
     * @return true when PAID or CONFIRMED
     */
    public boolean requiresInventoryRestoreOnCancel() {
        return this == PAID || this == CONFIRMED;
    }

    /**
     * Indicates whether a customer may cancel an order in this status.
     *
     * @return true when not shipped, delivered, or already cancelled
     */
    public boolean isCancellableByCustomer() {
        return this != SHIPPED && this != DELIVERED && this != CANCELLED;
    }

    /**
     * Indicates whether the order is eligible for GST tax invoice generation.
     *
     * @return true when PAID, CONFIRMED, SHIPPED, or DELIVERED
     */
    public boolean isInvoiceEligible() {
        return this == PAID || this == CONFIRMED || this == SHIPPED || this == DELIVERED;
    }

    /**
     * Checks whether an order may move to the requested next lifecycle state.
     * Payment services perform PAYMENT_PENDING to PAID; administrative updates
     * use the same transition matrix for fulfillment and cancellation.
     *
     * @param target requested next status
     * @return true when the transition is part of the supported order lifecycle
     */
    public boolean canTransitionTo(OrderStatus target) {
        if (target == null || target == this || isTerminal()) {
            return false;
        }
        return switch (this) {
            case PLACED -> target == PAYMENT_PENDING || target == CANCELLED;
            case PAYMENT_PENDING -> target == CANCELLED;
            case PAID -> target == CONFIRMED || target == CANCELLED;
            case CONFIRMED -> target == SHIPPED || target == CANCELLED;
            case SHIPPED -> target == DELIVERED;
            case DELIVERED, CANCELLED -> false;
        };
    }
}
