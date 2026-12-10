package com.amazon.mvp.dto;

import com.amazon.mvp.enums.OrderStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Period-based analytics contract for the admin dashboard. */
public record AdminDashboardAnalyticsDto(
        String range,
        LocalDate periodStart,
        LocalDate periodEndExclusive,
        LocalDate previousPeriodStart,
        LocalDate previousPeriodEndExclusive,
        String timezone,
        MoneyComparison revenue,
        CountComparison orders,
        CountComparison activeCustomers,
        boolean conversionTrackingAvailable,
        BigDecimal conversionRatePercent,
        List<DashboardBucketDto> series,
        List<OrderStatusBreakdownDto> orderStatuses,
        List<TopSellingProductDto> topProducts) {

    public record MoneyComparison(BigDecimal current, BigDecimal previous, BigDecimal changePercent) {}

    public record CountComparison(long current, long previous, BigDecimal changePercent) {}

    public record DashboardBucketDto(String bucketStart, String label, BigDecimal capturedRevenue, long orders) {}

    public record OrderStatusBreakdownDto(OrderStatus status, long count) {}

    public record TopSellingProductDto(
            Long productId,
            String sku,
            String title,
            String categoryName,
            String imageUrl,
            long unitsSold,
            BigDecimal revenue) {}
}
