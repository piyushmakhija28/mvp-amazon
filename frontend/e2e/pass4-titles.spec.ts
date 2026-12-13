import { expect, test } from '@playwright/test';
import { mockApi, seedScreenshotUser, selectScreenshotRole } from './fixtures/screenshots';

test('sets titles for storefront, product and admin navigation', async ({ page }) => {
  await mockApi(page);
  await page.goto('/');
  await expect(page).toHaveTitle('Home · Marketlane');
  await page.goto('/products/16');
  await expect(page).toHaveTitle('Tri-Ply Steel Kadai · Marketlane');
  await page.goto('/auth/login');
  await expect(page).toHaveTitle('Sign in · Marketlane');
  await selectScreenshotRole(page, 'admin');
  await seedScreenshotUser(page, 'admin');
  await page.goto('/admin/orders');
  await expect(page).toHaveTitle('Orders · Admin · Marketlane');
  await page.goto('/admin');
  await expect(page).toHaveTitle('Overview · Admin · Marketlane');
});
