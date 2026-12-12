import { expect, test, type Page } from '@playwright/test';
import { mkdir } from 'node:fs/promises';
import path from 'node:path';
import {
  installScreenshotFixtures,
  seedScreenshotUser,
  selectScreenshotRole,
} from './fixtures/screenshots';

const screenshotPhase =
  process.env['SCREENSHOT_PHASE'] === 'before' ? 'before' : 'after';
const screenshotDir = path.resolve(
  '..',
  'docs',
  'design',
  'screenshots',
  screenshotPhase,
);
const viewports = [
  { width: 1440, height: 900, label: 'desktop' },
  { width: 1920, height: 1080, label: 'wide' },
  { width: 390, height: 844, label: 'mobile' },
] as const;

async function capture(page: Page, name: string): Promise<void> {
  await page.waitForLoadState('domcontentloaded').catch(() => undefined);
  await page.evaluate(() => window.scrollTo(0, 0));
  await page.waitForTimeout(450);
  if (screenshotPhase === 'after') {
    const pageWidth = await page.evaluate(() =>
      Math.max(document.documentElement.scrollWidth, document.body.scrollWidth),
    );
    expect(
      pageWidth,
      name + ' should not create horizontal page overflow',
    ).toBeLessThanOrEqual(page.viewportSize()?.width ?? 0);
    await expect(page.locator('body')).not.toContainText(
      /TS\d{4}|Cannot find module/i,
    );
  }
  await page.screenshot({ path: path.join(screenshotDir, `${name}.png`) });
}

for (const viewport of viewports) {
  test(`captures Marketlane baseline at ${viewport.width}x${viewport.height}`, async ({
    page,
  }) => {
    test.setTimeout(300_000);
    await mkdir(screenshotDir, { recursive: true });
    await page.setViewportSize({
      width: viewport.width,
      height: viewport.height,
    });
    await installScreenshotFixtures(page);

    await page.goto('/');
    await capture(page, `${viewport.label}-home`);
    await page.locator('.cart-trigger').click();
    await capture(page, `${viewport.label}-cart-drawer`);
    await page.goto('/products/16');
    await capture(page, `${viewport.label}-product-detail`);
    await page.locator('#reviews-tab').click();
    await page.locator('#reviews-panel').scrollIntoViewIfNeeded();
    await capture(page, `${viewport.label}-product-reviews`);

    await page.goto('/auth/login');
    await capture(page, `${viewport.label}-auth`);

    await seedScreenshotUser(page, 'buyer');
    for (const [name, route] of [
      ['cart', '/cart'],
      ['checkout', '/checkout'],
      ['orders', '/orders'],
      ['account', '/account'],
    ] as const) {
      await page.goto(route);
      await capture(page, `${viewport.label}-${name}`);
    }

    await selectScreenshotRole(page, 'admin');
    await seedScreenshotUser(page, 'admin');
    await page.goto('/admin');
    await capture(page, `${viewport.label}-admin-overview`);
    await page.goto('/admin/products');
    await page.getByRole('button', { name: 'Add product' }).click();
    await expect(page.getByRole('dialog')).toBeVisible();
    await expect(page.locator('#p-price')).toHaveValue('');
    await expect(page.locator('#p-mrp')).toHaveValue('');
    await capture(page, `${viewport.label}-admin-product-drawer`);
    await page
      .getByRole('dialog')
      .getByRole('button', { name: 'Close' })
      .click();
    if (viewport.width <= 820) {
      await page.getByRole('button', { name: 'Open admin navigation' }).click();
      await expect(
        page.getByRole('navigation', { name: 'Admin sections' }),
      ).toBeVisible();
      await page.getByRole('link', { name: 'Support tickets' }).click();
      await expect(page).toHaveURL(/\/admin\/support-tickets$/);
    } else {
      await page.getByRole('button', { name: 'Toggle sidebar width' }).click();
      await expect(page.locator('.admin-shell')).toHaveClass(/is-collapsed/);
      await page.getByRole('button', { name: 'Toggle sidebar width' }).click();
    }
    for (const [name, route] of [
      ['products', '/admin/products'],
      ['inventory-ledger', '/admin/inventory-ledger'],
      ['categories', '/admin/categories'],
      ['coupons', '/admin/coupons'],
      ['orders', '/admin/orders'],
      ['returns', '/admin/returns'],
      ['reviews', '/admin/reviews'],
      ['support-tickets', '/admin/support-tickets'],
      ['customers', '/admin/customers'],
    ] as const) {
      await page.goto(route);
      if (name === 'products') {
        const actions = page.locator(
          'summary[aria-label="Actions for Tri-Ply Steel Kadai"]',
        );
        await actions.click();
        await expect(
          page.getByRole('button', {
            name: 'Archive product Tri-Ply Steel Kadai',
          }),
        ).toBeVisible();
        await actions.click();
      }
      await capture(page, `${viewport.label}-admin-${name}`);
    }
  });
}
