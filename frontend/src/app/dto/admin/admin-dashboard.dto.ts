import type { ProductSummaryDto } from '../shared';

/**
 * Aggregate KPI metrics for the administrator dashboard.
 */
export interface AdminDashboardDto {
  readonly totalRevenue: number;
  readonly totalOrders: number;
  readonly pendingOrders: number;
  readonly totalProducts: number;
  readonly lowStockProducts: number;
  readonly lowStockProductList: readonly ProductSummaryDto[];
  readonly totalUsers: number;
}

/** Period metrics used by the administrator business overview. */
export interface AdminDashboardAnalyticsDto {
  readonly range: '7d' | '30d' | '12m';
  readonly periodStart: string;
  readonly periodEndExclusive: string;
  readonly previousPeriodStart: string;
  readonly previousPeriodEndExclusive: string;
  readonly timezone: string;
  readonly revenue: { readonly current: number; readonly previous: number; readonly changePercent: number | null };
  readonly orders: { readonly current: number; readonly previous: number; readonly changePercent: number | null };
  readonly activeCustomers: { readonly current: number; readonly previous: number; readonly changePercent: number | null };
  readonly conversionTrackingAvailable: boolean;
  readonly conversionRatePercent: number | null;
  readonly series: readonly { readonly bucketStart: string; readonly label: string; readonly capturedRevenue: number; readonly orders: number }[];
  readonly orderStatuses: readonly { readonly status: string; readonly count: number }[];
  readonly topProducts: readonly {
    readonly productId: number;
    readonly sku: string;
    readonly title: string;
    readonly categoryName?: string;
    readonly imageUrl?: string;
    readonly unitsSold: number;
    readonly revenue: number;
  }[];
}
