import { expect, test } from '@playwright/test';
import path from 'node:path';
import { installScreenshotFixtures, mockApi } from './fixtures/screenshots';

for (const viewport of [{ width: 1440, height: 900, label: 'desktop' }, { width: 390, height: 844, label: 'mobile' }]) {
  test(`related products at ${viewport.width}px`, async ({ page }) => {
    await page.setViewportSize(viewport);
    await installScreenshotFixtures(page, false);
    await mockApi(page, async route => {
      if (!new URL(route.request().url()).pathname.endsWith('/products/17/related')) return false;
      await route.fulfill({ json: { success: true, data: [{ id: 18, title: 'Synthetic related item', price: 100 }] } });
      return true;
    });
    await page.goto('/products/17');
    const related = page.getByRole('heading', { name: /^More in / });
    await expect(related).toBeVisible();
    await related.scrollIntoViewIfNeeded();
    await expect(page.getByRole('link', { name: /Synthetic related item/ })).toHaveAttribute('href', '/products/18');
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(viewport.width);
    await page.screenshot({ path: path.resolve('..', 'docs/design/screenshots/after', `pass4-${viewport.label}-related.png`) });
  });
}
