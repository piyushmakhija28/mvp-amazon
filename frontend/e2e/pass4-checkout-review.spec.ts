import { expect, test } from '@playwright/test';
import path from 'node:path';
import { installScreenshotFixtures, seedScreenshotUser } from './fixtures/screenshots';

for (const viewport of [{ width: 1440, height: 900, label: 'desktop' }, { width: 390, height: 844, label: 'mobile' }]) {
  test(`checkout summary and review at ${viewport.width}px`, async ({ page }) => {
    await page.setViewportSize(viewport);
    await installScreenshotFixtures(page);
    await page.goto('/');
    await seedScreenshotUser(page, 'buyer');
    await page.goto('/checkout');
    await expect(page.getByRole('link', { name: 'Back to bag' })).toBeVisible();
    await expect(page.getByRole('search')).toHaveCount(0);
    if (viewport.width < 960) await page.getByRole('button', { name: /Show summary/ }).click();
    await expect(page.getByLabel('Promo code')).toBeVisible();
    await page.getByRole('button', { name: 'Continue to payment' }).click();
    await expect(page.getByLabel('Promo code')).toBeVisible();
    if (viewport.width < 960) await page.getByRole('button', { name: /Hide summary/ }).click();
    await page.getByRole('radio', { name: 'Cash on delivery' }).check();
    await page.getByRole('button', { name: 'Review order' }).click();
    await expect(page.getByRole('heading', { name: 'Review your order' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Edit' })).toHaveCount(2);
    await expect(page.getByRole('button', { name: 'Place order', exact: true })).toBeVisible();
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(viewport.width);
    await page.evaluate(() => window.scrollTo(0, 0));
    await page.screenshot({ path: path.resolve('..', 'docs/design/screenshots/after', `pass4-${viewport.label}-checkout-review.png`) });
  });
}
