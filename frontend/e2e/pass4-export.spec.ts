import { expect, test } from '@playwright/test';
import path from 'node:path';
import { installScreenshotFixtures, mockApi, selectScreenshotRole } from './fixtures/screenshots';

for (const viewport of [{ width: 1440, height: 900, label: 'desktop' }, { width: 390, height: 844, label: 'mobile' }]) {
  test(`export filtered orders at ${viewport.width}px`, async ({ page }) => {
    await page.setViewportSize(viewport);
    await installScreenshotFixtures(page);
    let exportedStatus = '';
    let exportedSearch = '';
    await mockApi(page, async route => {
      const url = new URL(route.request().url());
      if (url.pathname !== '/api/v1/admin/orders/export') return false;
      exportedStatus = url.searchParams.get('status') ?? '';
      exportedSearch = url.searchParams.get('q') ?? '';
      await route.fulfill({ contentType: 'text/csv', body: 'Order number\r\nSYN-001\r\n' });
      return true;
    });
    await page.goto('/');
    await selectScreenshotRole(page, 'admin');
    await page.goto('/admin/orders');
    await page.getByLabel('Status', { exact: true }).selectOption('PAID');
    await page.screenshot({ path: path.resolve('..', 'docs/design/screenshots/after', `pass4-${viewport.label}-export.png`) });
    await page.getByPlaceholder('Search orders').fill('SYN');
    const download = page.waitForEvent('download');
    await page.getByRole('button', { name: 'Export CSV' }).click();
    expect((await download).suggestedFilename()).toBe('orders.csv');
    expect(exportedStatus).toBe('PAID');
    expect(exportedSearch).toBe('SYN');
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(viewport.width);
  });
}
