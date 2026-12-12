import type { Page } from '@playwright/test';
import type { AdminDashboardAnalyticsDto, AdminDashboardDto } from '../../src/app/dto/admin/admin-dashboard.dto';
import type { ApiResponseDto, CartDto, PageDto, PaymentConfigurationDto, UserDto } from '../../src/app/dto/shared';

const buyer: UserDto = {
  id: 1,
  fullName: 'Marketlane customer',
  email: 'customer@example.test',
  role: 'CUSTOMER',
  twoFactorEnabled: true,
  enabled: true,
  createdAt: '2026-01-01T00:00:00Z'
};

const emptyCart: CartDto = {
  id: 1,
  items: [],
  totalItems: 0,
  subtotal: 0,
  estimatedGst: 0,
  deliveryFee: 0,
  grandTotal: 0
};

const emptyPage: PageDto<never> = {
  content: [],
  pagination: { page: 0, size: 20, totalElements: 0, totalPages: 0, last: true }
};

const dashboard: AdminDashboardDto = {
  totalRevenue: 0,
  totalOrders: 0,
  pendingOrders: 0,
  totalProducts: 0,
  lowStockProducts: 0,
  lowStockProductList: [],
  totalUsers: 0
};

const analytics: AdminDashboardAnalyticsDto = {
  range: '30d',
  periodStart: '2026-11-11',
  periodEndExclusive: '2026-12-11',
  previousPeriodStart: '2026-10-12',
  previousPeriodEndExclusive: '2026-11-11',
  timezone: 'Asia/Kolkata',
  revenue: { current: 0, previous: 0, changePercent: null },
  orders: { current: 0, previous: 0, changePercent: null },
  activeCustomers: { current: 0, previous: 0, changePercent: null },
  conversionTrackingAvailable: false,
  conversionRatePercent: null,
  series: [],
  orderStatuses: [],
  topProducts: []
};

const paymentConfig: PaymentConfigurationDto = { razorpayEnabled: false };

export async function installScreenshotFixtures(page: Page, seedAuth = true): Promise<void> {
  await page.addInitScript((shouldSeedAuth) => {
    if (!shouldSeedAuth) return;
    const selectedRole = sessionStorage.getItem('screenshot-role') === 'admin' ? 'admin' : 'buyer';
    const user = selectedRole === 'admin'
      ? { id: 2, fullName: 'Marketlane operator', email: 'operator@example.test', role: 'ADMIN', twoFactorEnabled: true, enabled: true, createdAt: '2026-01-01T00:00:00Z' }
      : { id: 1, fullName: 'Marketlane customer', email: 'customer@example.test', role: 'CUSTOMER', twoFactorEnabled: true, enabled: true, createdAt: '2026-01-01T00:00:00Z' };
    localStorage.setItem('amazon_mvp_access_token', 'screenshot-only-token');
    localStorage.setItem('amazon_mvp_refresh_token', 'screenshot-only-refresh');
    localStorage.setItem('amazon_mvp_user', JSON.stringify(user));
  }, seedAuth);

  await page.route('**/api/v1/**', async (route) => {
    const path = new URL(route.request().url()).pathname.replace('/api/v1', '');
    let data: unknown;

    if (path === '/auth/me') data = buyer;
    else if (path === '/cart') data = emptyCart;
    else if (path === '/wishlist' || path === '/addresses' || path === '/admin/categories') data = [];
    else if (path === '/payments/config') data = paymentConfig;
    else if (path === '/admin/dashboard') data = dashboard;
    else if (path === '/admin/dashboard/analytics') data = analytics;
    else if (path.startsWith('/admin/') || path === '/orders' || path === '/returns' || path === '/tickets' || path === '/users/me/notifications') data = emptyPage;
    else if (path === '/orders/quote') data = { subtotal: 0, gstAmount: 0, shippingFee: 0, discountAmount: 0, grandTotal: 0 };
    else {
      await route.continue();
      return;
    }

    const response: ApiResponseDto<unknown> = {
      success: true,
      status: 200,
      message: 'Screenshot fixture',
      timestamp: new Date().toISOString(),
      data
    };
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(response) });
  });
}

export async function seedScreenshotUser(page: Page, role: 'buyer' | 'admin'): Promise<void> {
  const user = role === 'admin'
    ? { id: 2, fullName: 'Marketlane operator', email: 'operator@example.test', role: 'ADMIN', twoFactorEnabled: true, enabled: true, createdAt: '2026-01-01T00:00:00Z' }
    : buyer;
  await page.evaluate((value) => {
    localStorage.setItem('amazon_mvp_access_token', 'screenshot-only-token');
    localStorage.setItem('amazon_mvp_refresh_token', 'screenshot-only-refresh');
    localStorage.setItem('amazon_mvp_user', JSON.stringify(value));
  }, user);
}

export async function selectScreenshotRole(page: Page, role: 'buyer' | 'admin'): Promise<void> {
  await page.evaluate((value) => sessionStorage.setItem('screenshot-role', value), role);
}

