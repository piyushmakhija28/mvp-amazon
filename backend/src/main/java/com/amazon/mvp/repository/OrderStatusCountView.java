package com.amazon.mvp.repository;

import com.amazon.mvp.enums.OrderStatus;

/** Scalar order-status aggregate row. */
public interface OrderStatusCountView {
    OrderStatus getStatus();
    Long getCount();
}
