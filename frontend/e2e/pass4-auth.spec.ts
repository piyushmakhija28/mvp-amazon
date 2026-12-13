import { expect, test } from '@playwright/test';
import { mockApi } from './fixtures/screenshots';

test.use({ trace: 'off', screenshot: 'off' });

test('sign-in validates input and displays a rejected response', async ({ page }) => {
  let attempts = 0;
  await mockApi(page, async (route) => {
    if (!route.request().url().endsWith('/api/v1/auth/login')) return false;
    attempts += 1;
    await route.fulfill({ status: 401, json: { success: false, message: 'Sign-in rejected' } });
    return true;
  });
  await page.goto('/auth/login');
  await page.getByLabel('Email', { exact: true }).fill('invalid');
  await page.getByLabel('Password', { exact: true }).fill(crypto.randomUUID());
  await page.getByRole('button', { name: 'Continue', exact: true }).click();
  await expect(page.getByRole('alert')).toContainText('valid email');
  expect(attempts).toBe(0);
  await page.getByLabel('Email', { exact: true }).fill('customer@example.test');
  await page.getByRole('button', { name: 'Continue', exact: true }).click();
  await expect(page.getByRole('alert')).toContainText('Sign-in rejected');
  expect(attempts).toBe(1);
  await expect(page).toHaveURL(/\/auth\/login/);
});
