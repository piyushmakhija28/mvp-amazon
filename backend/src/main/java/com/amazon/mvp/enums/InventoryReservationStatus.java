package com.amazon.mvp.enums;

/** Durable lifecycle states for inventory held by an order. */
public enum InventoryReservationStatus {
    ACTIVE,
    CONSUMED,
    RELEASED,
    RESTOCKED
}
