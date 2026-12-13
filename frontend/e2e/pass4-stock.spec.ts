import { expect, test } from '@playwright/test';
import path from 'node:path';
import { installScreenshotFixtures, mockApi } from './fixtures/screenshots';

for (const viewport of [{ width: 1440, height: 900, label: 'desktop' }, { width: 390, height: 844, label: 'mobile' }]) {
  test(`out-of-stock catalog and product at ${viewport.width}px`, async ({ page }) => {
    await page.setViewportSize(viewport);
    await installScreenshotFixtures(page, false);
    await mockApi(page, async route => {
      if (new URL(route.request().url()).pathname !== '/api/v1/products/18') return false;
      await route.fulfill({ json: { success: true, data: {
        id: 18, sku: 'SYN-18', title: 'Synthetic item', price: 100, mrp: 100, discountPercent: 0,
        averageRating: 0, reviewCount: 0, stockQuantity: 0, availableStockQuantity: 0,
        description: 'Synthetic product.', gstRatePercent: 0, ratingHistogram: {}, active: true,
        imageUrl: 'data:image/svg+xml,%3Csvg xmlns="http://www.w3.org/2000/svg" width="80" height="80"%3E%3Crect width="80" height="80" fill="%230e6b5c"/%3E%3C/svg%3E',
        galleryUrls: [], isPrimeEligible: false
      } } });
      return true;
    });
    await page.goto('/');
    await expect(page.locator('#price-cap-slider')).toHaveCount(0);
    const card = page.locator('.product-card').filter({ hasText: 'Linen Table Runner' });
    await expect(card.getByRole('button', { name: 'Out of stock' })).toBeDisabled();
    await expect(card.getByRole('button', { name: /Add .* to bag/ })).toHaveCount(0);
    await page.goto('/products/18');
    const unavailable = page.getByRole('button', { name: 'Out of stock' });
    await expect(unavailable).toBeDisabled();
    await expect(unavailable).toHaveAttribute('aria-disabled', 'true');
    await expect(page.getByRole('button', { name: 'Add to bag', exact: true })).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'Buy now', exact: true })).toHaveCount(0);
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(viewport.width);
    await page.screenshot({ path: path.resolve('..', 'docs/design/screenshots/after', `pass4-${viewport.label}-out-of-stock.png`) });
  });
}
