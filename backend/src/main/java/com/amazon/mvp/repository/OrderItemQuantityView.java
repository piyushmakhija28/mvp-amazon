package com.amazon.mvp.repository;

/**
 * Projection of total ordered quantity for one order.
 */
public interface OrderItemQuantityView {

    /**
     * Returns the order identifier.
     *
     * @return order identifier
     */
    Long getOrderId();

    /**
     * Returns the sum of item quantities in the order.
     *
     * @return total quantity
     */
    Long getItemCount();

    /** Customer display name for the order; no email or phone is selected. */
    String getCustomerName();
}
