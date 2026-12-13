import { expect, test } from '@playwright/test';
import { mockApi } from './fixtures/screenshots';

test('fixture overrides take precedence and unknown API requests stay offline', async ({ page }) => {
  await mockApi(page, async (route) => {
    if (!route.request().url().endsWith('/api/v1/fixture-override')) return false;
    await route.fulfill({ status: 200, json: { marker: 'synthetic' } });
    return true;
  });
  await page.goto('/');
  const result = await page.evaluate(async () => {
    const overridden = await fetch('/api/v1/fixture-override');
    const unknown = await fetch('/api/v1/fixture-unhandled');
    return { body: await overridden.json(), status: unknown.status };
  });
  expect(result).toEqual({ body: { marker: 'synthetic' }, status: 501 });
});
