import { expect, test, type Page } from '@playwright/test';
import { mkdir } from 'node:fs/promises';
import path from 'node:path';
import { installScreenshotFixtures, seedScreenshotUser } from './fixtures/screenshots';

const screenshotPhase = process.env['SCREENSHOT_PHASE'] === 'before' ? 'before' : 'after';
const screenshotDir = path.resolve('..', 'docs', 'design', 'screenshots', screenshotPhase);
const viewports = [
  { width: 1440, height: 900, label: 'desktop' },
  { width: 390, height: 844, label: 'mobile' }
] as const;

async function capture(page: Page, name: string): Promise<void> {
  await page.waitForLoadState('domcontentloaded').catch(() => undefined);
  await page.waitForTimeout(450);
  if (screenshotPhase === 'after') {
    const pageWidth = await page.evaluate(() => Math.max(document.documentElement.scrollWidth, document.body.scrollWidth));
    expect(pageWidth, name + ' should not create horizontal page overflow').toBeLessThanOrEqual(page.viewportSize()?.width ?? 0);
    await expect(page.locator('body')).not.toContainText(/TS\d{4}|Cannot find module/i);
  }
  await page.screenshot({ path: path.join(screenshotDir, `${name}.png`) });
}

for (const viewport of viewports) {
  test(`captures Marketlane baseline at ${viewport.width}x${viewport.height}`, async ({ page }) => {
    test.setTimeout(300_000);
    await mkdir(screenshotDir, { recursive: true });
    await page.setViewportSize({ width: viewport.width, height: viewport.height });
    await installScreenshotFixtures(page, false);

    await page.goto('/');
    await capture(page, `${viewport.label}-home`);

    await page.goto('/products/16');
    await capture(page, `${viewport.label}-product-detail`);

    await page.goto('/auth/login');
    await capture(page, `${viewport.label}-auth`);

    if (screenshotPhase !== 'before') await seedScreenshotUser(page, 'buyer');
    for (const [name, route] of [
      ['cart', '/cart'],
      ['checkout', '/checkout'],
      ['orders', '/orders'],
      ['account', '/account']
    ] as const) {
      await page.goto(route);
      await capture(page, `${viewport.label}-${name}`);
    }

    if (screenshotPhase !== 'before') await seedScreenshotUser(page, 'admin');
    await page.goto('/admin');
    await capture(page, `${viewport.label}-admin-overview`);
    for (const [name, route] of [
      ['products', '/admin/products'],
      ['inventory-ledger', '/admin/inventory-ledger'],
      ['categories', '/admin/categories'],
      ['coupons', '/admin/coupons'],
      ['orders', '/admin/orders'],
      ['returns', '/admin/returns'],
      ['reviews', '/admin/reviews'],
      ['support-tickets', '/admin/support-tickets'],
      ['customers', '/admin/customers']
    ] as const) {
      if (screenshotPhase === 'before') {
        const legacySectionIds: Record<string, string> = {
          'inventory-ledger': 'inventory-audit',
          'support-tickets': 'tickets',
          customers: 'users'
        };
        await page.locator(`#admin-tab-${legacySectionIds[name] ?? name}`).click();
      } else {
        await page.goto(route);
      }
      await capture(page, `${viewport.label}-admin-${name}`);
    }
  });
}
