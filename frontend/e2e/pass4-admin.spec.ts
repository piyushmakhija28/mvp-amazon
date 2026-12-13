import { expect, test } from '@playwright/test';
import { installScreenshotFixtures, mockApi, selectScreenshotRole } from './fixtures/screenshots';

test('admin creates a product, updates an order and records COD collection', async ({ page }) => {
  await installScreenshotFixtures(page);
  let product: Record<string, unknown> | undefined;
  let status = 'SHIPPED';
  let paymentStatus = 'COLLECTION_PENDING';
  let collected = false;
  const order = () => ({ id: 702, orderNumber: 'SYN-702', status, itemCount: 1,
    grandTotal: 100, createdAt: '2026-01-01T00:00:00Z', paymentMethod: 'COD', paymentStatus });
  await mockApi(page, async route => {
    const request = route.request();
    const path = new URL(request.url()).pathname;
    const reply = async (data: unknown) => route.fulfill({ json: { success: true, data } });
    if (path === '/api/v1/admin/products' && request.method() === 'POST') {
      product = { ...request.postDataJSON(), id: 999, active: true };
      await reply(product); return true;
    }
    if (path === '/api/v1/admin/products' && request.method() === 'GET' && product) {
      await reply({ content: [product], pagination: { page: 0, size: 50, totalElements: 1, totalPages: 1, last: true } }); return true;
    }
    if (path === '/api/v1/admin/orders' && request.method() === 'GET') {
      await reply({ content: [order()], pagination: { page: 0, size: 20, totalElements: 1, totalPages: 1, last: true } }); return true;
    }
    if (path === '/api/v1/admin/orders/702/status' && request.method() === 'PATCH') {
      status = request.postDataJSON().status;
      await reply(order()); return true;
    }
    if (path === '/api/v1/admin/orders/702/cod-collection' && request.method() === 'POST') {
      collected = true; paymentStatus = 'COLLECTED';
      await reply({ orderNumber: 'SYN-702' }); return true;
    }
    return false;
  });
  await page.goto('/');
  await selectScreenshotRole(page, 'admin');
  await page.goto('/admin/products');
  await page.getByRole('button', { name: 'Add product', exact: true }).click();
  await page.getByLabel('SKU').fill('SYN-999');
  await page.getByLabel('Title', { exact: true }).fill('Synthetic item');
  await page.getByLabel('Price (INR)').fill('100');
  await page.getByLabel('MRP (INR)').fill('120');
  await page.getByRole('spinbutton', { name: 'Stock' }).fill('5');
  await page.getByLabel('GST rate (%)').fill('18');
  await page.getByLabel('Description', { exact: true }).fill('Synthetic product.');
  await page.getByRole('button', { name: 'Save Product' }).click();
  await expect(page.locator('.data-table tbody tr').filter({ hasText: 'SYN-999' })).toBeVisible();
  expect(product).toMatchObject({ sku: 'SYN-999', title: 'Synthetic item' });
  await page.goto('/admin/orders');
  const row = page.locator('.data-table tbody tr').filter({ hasText: 'SYN-702' });
  await row.locator('summary').click();
  await row.getByRole('button', { name: 'Manage' }).click();
  await page.getByLabel('Update status for order SYN-702').selectOption('DELIVERED');
  await expect(row).toContainText('Delivered');
  await page.getByRole('dialog').getByRole('button', { name: 'Close' }).click();
  await row.locator('summary').click();
  await row.getByRole('button', { name: 'Manage' }).click();
  await page.getByRole('button', { name: 'Record cash collected' }).click();
  await expect(row).toContainText('COLLECTED');
  expect(collected).toBe(true);
});
