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
  await page.getByRole('button', { name: 'Sign in', exact: true }).click();
  await expect(page.getByRole('alert')).toContainText('valid email');
  expect(attempts).toBe(0);
  await page.getByLabel('Email', { exact: true }).fill('customer@example.test');
  await page.getByRole('button', { name: 'Sign in', exact: true }).click();
  await expect(page.getByRole('alert')).toContainText('Sign-in rejected');
  expect(attempts).toBe(1);
  await expect(page).toHaveURL(/\/auth\/login/);
});

test('hides demo helpers outside demo mode and supports password visibility and blur errors', async ({ page }) => {
  await mockApi(page, async (route) => {
    if (!route.request().url().endsWith('/api/v1/payments/config')) return false;
    await route.fulfill({ json: { success: true, data: { razorpayEnabled: true } } });
    return true;
  });
  await page.goto('/auth/login');
  await expect(page.getByRole('button', { name: 'Demo Buyer' })).toHaveCount(0);
  const email = page.getByLabel('Email', { exact: true });
  await email.fill('invalid');
  await email.blur();
  await expect(page.getByText('Enter a valid email address.')).toBeVisible();
  const password = page.getByLabel('Password', { exact: true });
  const toggle = page.getByRole('button', { name: 'Show password' });
  await expect(password).toHaveAttribute('type', 'password');
  await toggle.click();
  await expect(password).toHaveAttribute('type', 'text');
  await expect(page.getByRole('button', { name: 'Hide password' })).toHaveAttribute('aria-pressed', 'true');
});
