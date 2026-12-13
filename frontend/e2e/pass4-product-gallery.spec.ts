import { expect, test } from '@playwright/test';
import path from 'node:path';
import { mockApi, seedScreenshotUser, selectScreenshotRole } from './fixtures/screenshots';

test('validates and saves gallery URLs when editing a product', async ({ page }) => {
  let saved: Record<string, unknown> | undefined;
  const product = {
    id: 901, sku: 'TEST-901', title: 'Synthetic item', description: 'Synthetic item.', active: true,
    price: 10, mrp: 12, gstRatePercent: 18, stockQuantity: 5, availableStockQuantity: 5,
    averageRating: 0, reviewCount: 0, isPrimeEligible: true, category: { id: 1, name: 'Example' },
    imageUrl: 'https://example.test/main.png', galleryUrls: ['https://example.test/first.png']
  };
  await mockApi(page, async (route) => {
    const request = route.request();
    const path = new URL(request.url()).pathname;
    if (path === '/api/v1/admin/products' && request.method() === 'GET') {
      await route.fulfill({ json: { success: true, data: { content: [product],
        pagination: { page: 0, size: 50, totalElements: 1, totalPages: 1, last: true } } } });
      return true;
    }
    if (path === '/api/v1/admin/products/901' && request.method() === 'PUT') {
      saved = request.postDataJSON();
      await route.fulfill({ json: { success: true, data: product } });
      return true;
    }
    return false;
  });
  await page.route('https://example.test/**', (route) => {
    if (route.request().url().endsWith('/second.png')) return route.abort();
    return route.fulfill({ contentType: 'image/svg+xml',
      body: '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><rect width="64" height="64" fill="#d6e8e1"/></svg>' });
  });
  await page.goto('/');
  await selectScreenshotRole(page, 'admin');
  await seedScreenshotUser(page, 'admin');
  await page.goto('/admin/products');
  await page.locator('summary[aria-label="Actions for Synthetic item"]').click();
  await page.getByRole('button', { name: 'Edit product Synthetic item' }).click();
  await expect(page.getByLabel('Gallery URL 1')).toHaveValue('https://example.test/first.png');
  await expect(page.locator('.gallery-preview img')).toBeVisible();
  await page.getByLabel('Image URL').fill('http://example.test/bad.png');
  await page.getByRole('button', { name: 'Save Product' }).click();
  await expect(page.getByRole('alert')).toContainText('valid HTTPS URL');
  expect(saved).toBeUndefined();
  await page.getByLabel('Image URL').fill('https://example.test/main.png');
  await expect(page.getByRole('alert')).toHaveCount(0);
  await page.getByRole('button', { name: 'Add gallery image' }).click();
  await page.getByLabel('Gallery URL 2').fill('https://example.test/second.png');
  await expect(page.getByText('No preview')).toBeVisible();
  for (const viewport of [{ width: 1440, height: 900, name: 'desktop' }, { width: 390, height: 844, name: 'mobile' }]) {
    await page.setViewportSize({ width: viewport.width, height: viewport.height });
    await page.getByRole('group', { name: 'Gallery images' }).scrollIntoViewIfNeeded();
    await page.screenshot({ path: path.resolve('..', 'docs', 'design', 'screenshots', 'after', `pass4-${viewport.name}-gallery.png`) });
  }
  await page.getByRole('button', { name: 'Remove gallery image 1' }).click();
  await page.getByRole('button', { name: 'Save Product' }).click();
  await expect.poll(() => saved).toMatchObject({
    imageUrl: 'https://example.test/main.png', galleryUrls: ['https://example.test/second.png'], isPrimeEligible: true
  });
});
