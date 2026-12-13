import { expect, test } from '@playwright/test';
import { mockApi } from './fixtures/screenshots';

test('bag drawer receives focus and restores it when closed with Escape', async ({ page }) => {
  await mockApi(page);
  await page.goto('/');
  const trigger = page.getByRole('button', { name: /Open bag/ });
  await trigger.click();
  const dialog = page.getByRole('dialog', { name: 'Your bag' });
  await expect(dialog).toBeVisible();
  await expect(dialog.getByRole('button', { name: 'Close bag' })).toBeFocused();
  await page.keyboard.press('Escape');
  await expect(dialog).toHaveCount(0);
  await expect(trigger).toBeFocused();
});

test('product purchase controls and review navigation retain their behaviour', async ({ page }) => {
  await mockApi(page);
  await page.goto('/products/16');
  await page.getByRole('button', { name: 'Increase quantity' }).click();
  await expect(page.getByRole('spinbutton', { name: 'Quantity' })).toHaveValue('2');
  await page.getByRole('link', { name: /rating,.*reviews/ }).click();
  await expect(page.getByRole('tabpanel', { name: /Reviews/ })).toBeVisible();
});
