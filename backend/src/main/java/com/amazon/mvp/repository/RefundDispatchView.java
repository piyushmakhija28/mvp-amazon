package com.amazon.mvp.repository;

import java.math.BigDecimal;

/** Minimal immutable data required to dispatch a persisted refund outside a database transaction. */
public interface RefundDispatchView {

    Long getId();

    String getTransactionId();

    String getProviderPaymentId();

    BigDecimal getAmount();

    String getCurrency();
}
