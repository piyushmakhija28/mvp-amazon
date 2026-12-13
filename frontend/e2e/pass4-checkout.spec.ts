import { expect, test } from '@playwright/test';
import { installScreenshotFixtures, mockApi } from './fixtures/screenshots';

test.use({ trace: 'off', screenshot: 'off' });

test('guest adds a product, signs in, and places a COD order', async ({ page }) => {
  await installScreenshotFixtures(page, false);
  let merged = false;
  let placed = false;
  let paidWithCod = false;
  const user = { id: 1, fullName: 'Synthetic customer', email: 'customer@example.test', role: 'CUSTOMER', enabled: true };
  const item = { id: 1, productId: 16, title: 'Tri-Ply Steel Kadai', unitPrice: 1499,
    quantity: 1, lineTotal: 1499, availableStockQuantity: 18, inStock: true };
  const cart = () => ({ id: 1, items: merged && !paidWithCod ? [item] : [], totalItems: merged && !paidWithCod ? 1 : 0,
    subtotal: 1499, estimatedGst: 0, deliveryFee: 0, grandTotal: 1499 });
  await mockApi(page, async route => {
    const request = route.request();
    const path = new URL(request.url()).pathname;
    const reply = async (data: unknown) => route.fulfill({ json: { success: true, data } });
    if (path === '/api/v1/auth/login' && request.method() === 'POST') {
      await reply({ requires2fa: false, tokens: { accessToken: crypto.randomUUID(), refreshToken: crypto.randomUUID(), user } }); return true;
    }
    if (path === '/api/v1/cart/merge' && request.method() === 'POST') {
      expect(request.postDataJSON().items).toEqual([{ productId: 16, quantity: 1 }]);
      merged = true; await reply(cart()); return true;
    }
    if (path === '/api/v1/cart' && request.method() === 'GET') { await reply(cart()); return true; }
    if (path === '/api/v1/orders' && request.method() === 'POST') {
      expect(request.postDataJSON().items).toEqual([{ productId: 16, quantity: 1 }]);
      placed = true; await reply({ id: 701 }); return true;
    }
    if (path === '/api/v1/payments/initiate' && request.method() === 'POST') {
      expect(request.postDataJSON().paymentMethod).toBe('COD');
      paidWithCod = true; await reply({ orderId: 701, status: 'COLLECTION_PENDING' }); return true;
    }
    if (path === '/api/v1/orders' && request.method() === 'GET') {
      const content = placed && paidWithCod ? [{ id: 701, orderNumber: 'SYN-701', status: 'CONFIRMED', itemCount: 1,
        grandTotal: 1499, createdAt: '2026-01-01T00:00:00Z', paymentMethod: 'COD', paymentStatus: 'COLLECTION_PENDING', primaryItemTitle: item.title }] : [];
      await reply({ content, pagination: { page: 0, size: 20, totalElements: content.length, totalPages: 1, last: true } }); return true;
    }
    return false;
  });
  await page.goto('/');
  await page.getByRole('link', { name: 'View Tri-Ply Steel Kadai' }).click();
  await page.getByRole('button', { name: 'Add to bag', exact: true }).click();
  await page.goto('/auth/login?returnUrl=%2Fcheckout');
  await page.getByLabel('Email', { exact: true }).fill('customer@example.test');
  await page.getByLabel('Password', { exact: true }).fill(crypto.randomUUID());
  await page.getByRole('button', { name: 'Continue', exact: true }).click();
  await expect(page).toHaveURL(/\/checkout/);
  await page.getByRole('button', { name: 'Continue to payment' }).click();
  await page.getByRole('radio', { name: 'Cash on delivery' }).check();
  await page.getByRole('button', { name: 'Review order' }).click();
  await page.getByRole('button', { name: 'Place order', exact: true }).click();
  await expect(page).toHaveURL(/\/orders/);
  await expect(page.getByRole('button', { name: /SYN-701/ })).toBeVisible();
  expect(merged && placed && paidWithCod).toBe(true);
});
