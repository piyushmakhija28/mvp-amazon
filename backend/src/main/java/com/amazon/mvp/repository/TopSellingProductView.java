package com.amazon.mvp.repository;

import java.math.BigDecimal;

/** Scalar top-product row for dashboard analytics. */
public interface TopSellingProductView {
    Long getProductId();
    String getSku();
    String getTitle();
    String getCategoryName();
    String getImageUrl();
    Long getUnitsSold();
    BigDecimal getRevenue();
}
