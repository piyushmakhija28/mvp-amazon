package com.amazon.mvp.repository;

import com.amazon.mvp.enums.PaymentMethod;
import com.amazon.mvp.enums.PaymentStatus;

/** Latest transaction summary used for paged order lists without per-order payment queries. */
public interface OrderPaymentSummaryView {

    Long getOrderId();

    PaymentMethod getPaymentMethod();

    PaymentStatus getPaymentStatus();
}
