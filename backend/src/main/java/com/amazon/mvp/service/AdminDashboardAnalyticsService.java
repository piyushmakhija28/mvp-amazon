package com.amazon.mvp.service;

import com.amazon.mvp.dto.AdminDashboardAnalyticsDto;
import com.amazon.mvp.dto.AdminDashboardAnalyticsDto.CountComparison;
import com.amazon.mvp.dto.AdminDashboardAnalyticsDto.DashboardBucketDto;
import com.amazon.mvp.dto.AdminDashboardAnalyticsDto.MoneyComparison;
import com.amazon.mvp.dto.AdminDashboardAnalyticsDto.OrderStatusBreakdownDto;
import com.amazon.mvp.dto.AdminDashboardAnalyticsDto.TopSellingProductDto;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.enums.OrderStatus;
import com.amazon.mvp.exception.BadRequestException;
import com.amazon.mvp.repository.OrderRepository;
import com.amazon.mvp.repository.OrderStatusCountView;
import com.amazon.mvp.repository.PaymentTransactionRepository;
import com.amazon.mvp.repository.TopSellingProductView;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Computes bounded date aggregates for the admin analytics endpoint. */
@Service
public class AdminDashboardAnalyticsService {

    private static final ZoneId STORE_ZONE = ZoneId.of("Asia/Kolkata");
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);
    private static final List<OrderStatus> SALES_STATUSES = List.of(
            OrderStatus.PAID, OrderStatus.CONFIRMED, OrderStatus.SHIPPED, OrderStatus.DELIVERED);

    private final OrderRepository orderRepository;
    private final PaymentTransactionRepository paymentRepository;

    public AdminDashboardAnalyticsService(OrderRepository orderRepository,
            PaymentTransactionRepository paymentRepository) {
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<AdminDashboardAnalyticsDto> getAnalytics(String rawRange) {
        Period period = periodFor(rawRange);
        Period previous = period.previous();

        BigDecimal revenue = money(paymentRepository.sumCapturedPaymentsBetween(period.startTime(), period.endTime()));
        BigDecimal previousRevenue = money(paymentRepository.sumCapturedPaymentsBetween(
                previous.startTime(), previous.endTime()));
        long orders = orderRepository.countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                period.startTime(), period.endTime());
        long previousOrders = orderRepository.countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                previous.startTime(), previous.endTime());
        long activeCustomers = orderRepository.countActiveCustomers(
                period.startTime(), period.endTime(), SALES_STATUSES);
        long previousActiveCustomers = orderRepository.countActiveCustomers(
                previous.startTime(), previous.endTime(), SALES_STATUSES);

        Map<LocalDate, BigDecimal> revenueByDate = decimalRows(
                paymentRepository.aggregateCapturedRevenueByDate(period.startTime(), period.endTime()));
        Map<LocalDate, Long> ordersByDate = longRows(
                orderRepository.aggregateOrderCountsByDate(period.startTime(), period.endTime()));
        List<DashboardBucketDto> series = buildSeries(period, revenueByDate, ordersByDate);

        Map<OrderStatus, Long> statusCounts = new EnumMap<>(OrderStatus.class);
        for (OrderStatus status : OrderStatus.values()) {
            statusCounts.put(status, 0L);
        }
        for (OrderStatusCountView row : orderRepository.aggregateStatusCounts(
                period.startTime(), period.endTime())) {
            statusCounts.put(row.getStatus(), row.getCount());
        }
        List<OrderStatusBreakdownDto> statusBreakdown = statusCounts.entrySet().stream()
                .map(entry -> new OrderStatusBreakdownDto(entry.getKey(), entry.getValue()))
                .toList();

        List<TopSellingProductDto> topProducts = paymentRepository.findTopSellingProducts(
                        period.startTime(), period.endTime(), SALES_STATUSES, PageRequest.of(0, 5))
                .stream().map(AdminDashboardAnalyticsService::toTopProduct).toList();

        AdminDashboardAnalyticsDto result = new AdminDashboardAnalyticsDto(
                period.range(), period.start(), period.end(), previous.start(), previous.end(), STORE_ZONE.getId(),
                new MoneyComparison(revenue, previousRevenue, percentageChange(revenue, previousRevenue)),
                new CountComparison(orders, previousOrders, percentageChange(orders, previousOrders)),
                new CountComparison(activeCustomers, previousActiveCustomers,
                        percentageChange(activeCustomers, previousActiveCustomers)),
                false, null, series, statusBreakdown, topProducts);
        return ApiResponseDto.ok(result, "Admin dashboard analytics retrieved", 200);
    }

    private static Period periodFor(String rawRange) {
        String range = rawRange == null ? "7d" : rawRange.trim().toLowerCase(Locale.ROOT);
        LocalDate today = LocalDate.now(STORE_ZONE);
        return switch (range) {
            case "7d" -> new Period(range, today.minusDays(6), today.plusDays(1), false);
            case "30d" -> new Period(range, today.minusDays(29), today.plusDays(1), false);
            case "12m" -> {
                LocalDate start = YearMonth.from(today).minusMonths(11).atDay(1);
                LocalDate end = YearMonth.from(today).plusMonths(1).atDay(1);
                yield new Period(range, start, end, true);
            }
            default -> throw new BadRequestException("range must be one of: 7d, 30d, 12m");
        };
    }

    private static List<DashboardBucketDto> buildSeries(Period period,
            Map<LocalDate, BigDecimal> revenueByDate, Map<LocalDate, Long> ordersByDate) {
        List<DashboardBucketDto> rows = new ArrayList<>();
        if (period.monthly()) {
            YearMonth month = YearMonth.from(period.start());
            YearMonth endMonth = YearMonth.from(period.end());
            while (month.isBefore(endMonth)) {
                LocalDate from = month.atDay(1);
                LocalDate to = month.plusMonths(1).atDay(1);
                BigDecimal revenue = ZERO;
                long orders = 0;
                for (LocalDate date = from; date.isBefore(to); date = date.plusDays(1)) {
                    revenue = revenue.add(revenueByDate.getOrDefault(date, ZERO));
                    orders += ordersByDate.getOrDefault(date, 0L);
                }
                rows.add(new DashboardBucketDto(month.toString(), month.toString(), money(revenue), orders));
                month = month.plusMonths(1);
            }
        } else {
            for (LocalDate date = period.start(); date.isBefore(period.end()); date = date.plusDays(1)) {
                rows.add(new DashboardBucketDto(date.toString(), date.toString(),
                        money(revenueByDate.getOrDefault(date, ZERO)), ordersByDate.getOrDefault(date, 0L)));
            }
        }
        return rows;
    }

    private static Map<LocalDate, BigDecimal> decimalRows(List<Object[]> rows) {
        Map<LocalDate, BigDecimal> values = new HashMap<>();
        for (Object[] row : rows) {
            values.put(asLocalDate(row[0]), money((BigDecimal) row[1]));
        }
        return values;
    }

    private static Map<LocalDate, Long> longRows(List<Object[]> rows) {
        Map<LocalDate, Long> values = new HashMap<>();
        for (Object[] row : rows) {
            values.put(asLocalDate(row[0]), ((Number) row[1]).longValue());
        }
        return values;
    }

    private static LocalDate asLocalDate(Object value) {
        if (value instanceof LocalDate date) return date;
        if (value instanceof Date date) return date.toLocalDate();
        throw new IllegalStateException("Unsupported SQL date result: " + value);
    }

    private static BigDecimal percentageChange(BigDecimal current, BigDecimal previous) {
        if (previous.signum() == 0) return null;
        return current.subtract(previous).multiply(BigDecimal.valueOf(100))
                .divide(previous, 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal percentageChange(long current, long previous) {
        if (previous == 0) return null;
        return BigDecimal.valueOf(current - previous).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(previous), 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal money(BigDecimal value) {
        return value == null ? ZERO : value.setScale(2, RoundingMode.HALF_UP);
    }

    private static TopSellingProductDto toTopProduct(TopSellingProductView row) {
        return new TopSellingProductDto(row.getProductId(), row.getSku(), row.getTitle(), row.getCategoryName(),
                row.getImageUrl(), row.getUnitsSold() == null ? 0 : row.getUnitsSold(), money(row.getRevenue()));
    }

    private record Period(String range, LocalDate start, LocalDate end, boolean monthly) {
        LocalDateTime startTime() { return start.atStartOfDay(); }
        LocalDateTime endTime() { return end.atStartOfDay(); }
        Period previous() {
            LocalDate previousStart = monthly ? start.minusMonths(12)
                    : start.minusDays(java.time.temporal.ChronoUnit.DAYS.between(start, end));
            return new Period(range, previousStart, start, monthly);
        }
    }
}
