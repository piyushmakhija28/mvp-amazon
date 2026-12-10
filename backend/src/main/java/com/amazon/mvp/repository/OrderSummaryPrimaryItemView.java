package com.amazon.mvp.repository;

/** First line-item snapshot for one order summary. */
public interface OrderSummaryPrimaryItemView {
    Long getOrderId();
    String getPrimaryItemTitle();
    String getPrimaryItemImageUrl();
}
