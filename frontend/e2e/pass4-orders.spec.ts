import { expect, test } from '@playwright/test';
import { mockApi, seedScreenshotUser } from './fixtures/screenshots';

test('deep links to an order and rejects an insecure tracking URL', async ({ page }) => {
  await mockApi(page, async (route) => {
    if (!route.request().url().endsWith('/api/v1/orders/701')) return false;
    await route.fulfill({ json: { success: true, data: {
      id: 701, orderNumber: 'TEST-701', status: 'SHIPPED', createdAt: '2026-01-01T00:00:00Z',
      shippedAt: '2026-01-02T00:00:00Z', trackingUrl: 'http://example.test/tracking',
      shippingFullName: 'Test customer', shippingPhone: '', shippingLine1: 'Example', shippingCity: 'Example',
      shippingState: 'Example', shippingPostalCode: '000000', shippingCountry: 'Example',
      subtotal: 0, cgstAmount: 0, sgstAmount: 0, igstAmount: 0, shippingFee: 0, grandTotal: 0,
      items: [], timeline: []
    } } });
    return true;
  });
  await page.goto('/');
  await seedScreenshotUser(page, 'buyer');
  await page.goto('/orders/701');
  await expect(page.getByRole('heading', { name: /TEST-701/ })).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Order progress' })).toBeVisible();
  await expect(page.getByRole('link', { name: 'Track shipment' })).toHaveCount(0);
  await page.goto('/orders');
  await page.getByRole('button', { name: /ML-2026-0701/ }).click();
  await expect(page).toHaveURL(/\/orders\/701$/);
});

test('opens the referenced order from an account notification', async ({ page }) => {
  await mockApi(page, async (route) => {
    if (!route.request().url().includes('/api/v1/users/me/notifications')) return false;
    await route.fulfill({ json: { success: true, data: {
      content: [{ id: 1, orderId: 701, orderNumber: 'TEST-701', eventType: 'SHIPPED', subject: 'Order update',
        message: 'Your order has shipped.', status: 'SENT', createdAt: '2026-01-01T00:00:00Z' }],
      pagination: { page: 0, size: 20, totalElements: 1, totalPages: 1, last: true }
    } } });
    return true;
  });
  await page.goto('/');
  await seedScreenshotUser(page, 'buyer');
  await page.goto('/account');
  await page.getByRole('link', { name: 'View order' }).click();
  await expect(page).toHaveURL(/\/orders\/701$/);
});

test('shows a way back when a deep-linked order does not exist', async ({ page }) => {
  await mockApi(page, async (route) => {
    if (!route.request().url().endsWith('/api/v1/orders/9999')) return false;
    await route.fulfill({ status: 404, json: { success: false, message: 'Not found' } });
    return true;
  });
  await page.goto('/');
  await seedScreenshotUser(page, 'buyer');
  await page.goto('/orders/9999');
  await expect(page.getByRole('heading', { name: 'Order not found' })).toBeVisible();
  await page.getByRole('link', { name: 'Back to orders' }).click();
  await expect(page).toHaveURL(/\/orders$/);
});
