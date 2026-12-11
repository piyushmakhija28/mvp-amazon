package com.amazon.mvp.enums;

/**
 * Lifecycle statuses and transition rules for customer return and exchange requests.
 */
public enum ReturnStatus {
    REQUESTED,
    APPROVED,
    DECLINED,
    RECEIVED,
    REFUNDED,
    EXCHANGED,
    CANCELLED;

    /**
     * Validates whether a return request may transition from this status to the target status.
     *
     * @param target target return status
     * @return true if the transition is permitted
     */
    public boolean canTransitionTo(ReturnStatus target) {
        if (target == null) {
            return false;
        }
        return switch (this) {
            case REQUESTED -> target == APPROVED || target == DECLINED || target == CANCELLED;
            case APPROVED -> target == RECEIVED || target == CANCELLED;
            case RECEIVED -> target == REFUNDED || target == EXCHANGED;
            case DECLINED, REFUNDED, EXCHANGED, CANCELLED -> false;
        };
    }
}
