import { expect, test, type Locator, type Page } from '@playwright/test';

async function signInWithDemoOtp(page: import('@playwright/test').Page, role: 'buyer' | 'admin'): Promise<void> {
  await page.goto('/auth/login');
  await page.getByRole('button', { name: role === 'buyer' ? 'Demo Buyer' : 'Demo Admin' }).click();

  const email = role === 'buyer' ? 'buyer@amazonmvp.com' : 'admin@amazonmvp.com';
  await expect(page.getByLabel('Email')).toHaveValue(email);
  await page.getByRole('button', { name: 'Sign in' }).click();

  const dialog = page.getByRole('dialog', { name: 'Two-Step Verification (2FA)' });
  await expect(dialog).toBeVisible();
  await dialog.getByRole('button', { name: 'Use Demo OTP' }).click();
  await dialog.getByRole('button', { name: 'Verify & Sign In' }).click();
  await expect(dialog).toBeHidden();
  if (role === 'admin') {
    await expect(page).toHaveURL(/\/admin(?:$|\?)/);
  }
}

async function registerAndSignInCustomer(page: import('@playwright/test').Page): Promise<void> {
  const email = `pw-flow-${Date.now()}@example.com`;
  const password = 'Playwright-Password-123!';
  await page.goto('/auth/login');
  await page.getByRole('tab', { name: 'Create Account' }).click();
  await page.getByLabel('Full Name').fill('Playwright Flow Customer');
  await page.getByLabel('Email', { exact: true }).fill(email);
  await page.getByLabel('Password (min 8 characters)').fill(password);
  await page.getByRole('checkbox').check();
  const signupResponse = page.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/auth/signup'));
  await page.getByRole('button', { name: 'Create account' }).click();
  expect((await signupResponse).status()).toBe(201);
  await page.getByLabel('Email', { exact: true }).fill(email);
  await page.getByLabel('Password').fill(password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  const dialog = page.getByRole('dialog', { name: 'Two-Step Verification (2FA)' });
  await expect(dialog).toBeVisible();
  await dialog.getByRole('button', { name: 'Use Demo OTP' }).click();
  await dialog.getByRole('button', { name: 'Verify & Sign In' }).click();
  await expect(dialog).toBeHidden();
}

async function clearBuyerCart(page: import('@playwright/test').Page): Promise<void> {
  const cartResponse = page.waitForResponse((response) =>
    response.request().method() === 'GET' && response.url().endsWith('/api/v1/cart'));
  await page.goto('/cart');
  expect((await cartResponse).ok()).toBeTruthy();
  const rows = page.locator('.cart-row');
  while (await rows.count() > 0) {
    const currentCount = await rows.count();
    const deleteResponse = page.waitForResponse((response) =>
      response.request().method() === 'DELETE' && /\/api\/v1\/cart\/items\/\d+$/.test(response.url()));
    await rows.first().getByRole('button', { name: 'Remove' }).click();
    expect((await deleteResponse).ok()).toBeTruthy();
    await expect(rows).toHaveCount(currentCount - 1);
  }
  await expect(page.getByRole('heading', { name: 'Your cart is empty' })).toBeVisible();
}

async function signOutFromHeader(page: import('@playwright/test').Page): Promise<void> {
  await page.getByRole('button', { name: 'Account', exact: true }).click();
  await page.getByRole('menuitem', { name: 'Sign out' }).click();
}

async function openRowActions(row: Locator): Promise<void> {
  const menu = row.locator('details.admin-row-menu');
  if (!(await menu.evaluate((element) => (element as HTMLDetailsElement).open))) {
    await menu.locator('summary').click();
  }
}

async function confirmAdminAction(page: Page, heading: string, label: string): Promise<void> {
  const dialog = page.getByRole('alertdialog', { name: heading });
  await expect(dialog).toBeVisible();
  await dialog.getByRole('button', { name: label, exact: true }).click();
}

async function openOrderDrawer(page: Page, row: Locator): Promise<Locator> {
  await openRowActions(row);
  await row.getByRole('button', { name: 'Manage' }).click();
  return page.getByRole('dialog');
}

async function firstAvailableCard(page: Page): Promise<Locator> {
  const card = page.locator('.product-card:has(button.add-cart-btn:not(:disabled))').first();
  await card.scrollIntoViewIfNeeded();
  await card.hover();
  return card;
}

test('buyer can sign in and persist profile settings through the backend API', async ({ page }) => {
  await signInWithDemoOtp(page, 'buyer');
  await page.goto('/account');

  const profileName = page.getByLabel('Full name');
  await expect(profileName).toBeVisible();
  const originalName = await profileName.inputValue();
  const phone = page.getByLabel('Phone (optional)');
  const originalPhone = await phone.inputValue();
  const updatedName = `Playwright Buyer ${Date.now()}`;
  await profileName.fill(updatedName);
  await phone.fill('+919876543211');
  await page.getByRole('button', { name: 'Save account settings' }).click();
  await expect(page.getByText('Account settings saved.')).toBeVisible();

  await page.reload();
  await expect(page.getByLabel('Full name')).toHaveValue(updatedName);
  await expect(page.getByLabel('Phone (optional)')).toHaveValue('+919876543211');

  await page.getByLabel('Full name').fill(originalName);
  await page.getByLabel('Phone (optional)').fill(originalPhone);
  await page.getByRole('button', { name: 'Save account settings' }).click();
  await expect(page.getByText('Account settings saved.')).toBeVisible();
});

test('buyer can create, change default, edit, and delete a saved delivery address', async ({ page }) => {
  await signInWithDemoOtp(page, 'buyer');
  await page.goto('/account');
  await expect(page.getByRole('heading', { name: 'Your saved addresses' })).toBeVisible();
  await page.getByRole('button', { name: 'Add address', exact: true }).click();

  const fullName = `PW Address ${Date.now()}`;
  await page.getByLabel('Full Name', { exact: true }).fill(fullName);
  const phoneInput = page.getByLabel('Phone', { exact: true });
  await phoneInput.fill('123');
  expect(await phoneInput.evaluate((element) => (element as HTMLInputElement).validity.patternMismatch)).toBe(true);
  await phoneInput.fill('+919876543213');
  await page.getByLabel('Address Line 1').fill('10 Browser Test Lane');
  await page.getByLabel('City').fill('Pune');
  await page.getByLabel('State').fill('Maharashtra');
  const postalCodeInput = page.getByLabel('Postal Code');
  await postalCodeInput.fill('123');
  expect(await postalCodeInput.evaluate((element) => (element as HTMLInputElement).validity.patternMismatch)).toBe(true);
  await postalCodeInput.fill('411002');
  const createPromise = page.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/addresses'));
  await page.getByRole('button', { name: 'Save address', exact: true }).click();
  expect((await createPromise).status()).toBe(201);

  const row = page.locator('.saved-address').filter({ hasText: fullName });
  await expect(row).toBeVisible();
  const addressId = await row.getAttribute('data-address-id');
  expect(addressId).toBeTruthy();
  if (await row.getByRole('button', { name: 'Make default' }).count()) {
    const defaultPromise = page.waitForResponse((response) => response.request().method() === 'PATCH' && response.url().endsWith(`/api/v1/addresses/${addressId}/default`));
    await row.getByRole('button', { name: 'Make default' }).click();
    expect((await defaultPromise).ok()).toBeTruthy();
  }
  await expect(row).toContainText('Default');

  await row.getByRole('button', { name: 'Edit' }).click();
  const updatedLine = '11 Updated Browser Test Lane';
  await page.getByLabel('Address Line 1').fill(updatedLine);
  const updatePromise = page.waitForResponse((response) => response.request().method() === 'PUT' && response.url().endsWith(`/api/v1/addresses/${addressId}`));
  await page.getByRole('button', { name: 'Save address changes' }).click();
  expect((await updatePromise).ok()).toBeTruthy();
  await expect(row).toContainText(updatedLine);

  page.once('dialog', (dialog) => dialog.accept());
  const deletePromise = page.waitForResponse((response) => response.request().method() === 'DELETE' && response.url().endsWith(`/api/v1/addresses/${addressId}`));
  await row.getByRole('button', { name: 'Delete' }).click();
  expect((await deletePromise).ok()).toBeTruthy();
  await expect(row).toHaveCount(0);
});

test('administrator can open the dashboard and load user accounts from the backend', async ({ page }) => {
  await signInWithDemoOtp(page, 'admin');

  await expect(page.getByRole('heading', { name: 'Overview' })).toBeVisible();
  await expect(page.getByRole('region', { name: 'Store overview' })).toBeVisible();
  await page.goto('/admin/customers');
  let signedInAdminRow = page.locator('tr').filter({ hasText: 'admin@amazonmvp.com' });
  for (let pageIndex = 0; pageIndex < 20 && await signedInAdminRow.count() === 0; pageIndex += 1) {
    const nextPage = page.getByRole('button', { name: 'Next' });
    if (await nextPage.isDisabled()) break;
    await nextPage.click();
  }
  await expect(signedInAdminRow.getByText('Signed-in admin')).toBeVisible();
  await expect(signedInAdminRow.getByRole('button')).toHaveCount(0);
  await page.goto('/admin/products');
  const productRows = page.locator('.data-table tbody tr');
  let productRow = productRows.first();
  for (let index = 0; index < await productRows.count(); index += 1) {
    const candidate = productRows.nth(index);
    await openRowActions(candidate);
    if (await candidate.getByRole('button', { name: /^Archive product / }).count()) {
      productRow = candidate;
      break;
    }
    await candidate.locator('details.admin-row-menu > summary').click();
  }
  const productTitle = (await productRow.locator('td').nth(1).innerText()).trim();
  await openRowActions(productRow);
  const archiveResponse = page.waitForResponse((response) =>
    response.url().includes('/api/v1/admin/products/'));
  await productRow.getByRole('button', { name: `Archive product ${productTitle}` }).click();
  await confirmAdminAction(page, 'Archive product', 'Archive');
  const archiveResult = await archiveResponse;
  expect(archiveResult.request().method()).toBe('DELETE');
  expect(archiveResult.ok()).toBeTruthy();
  await expect(page.getByText('Product archived.')).toBeVisible();

  await page.getByLabel('Show:').selectOption('archived');
  const archivedRow = page.locator('.data-table tbody tr').filter({ hasText: productTitle });
  await expect(archivedRow).toBeVisible();
  await openRowActions(archivedRow);
  const restoreResponse = page.waitForResponse((response) =>
    response.request().method() === 'PUT' && /\/api\/v1\/admin\/products\/\d+$/.test(response.url()));
  await archivedRow.getByRole('button', { name: 'Restore' }).click();
  expect((await restoreResponse).ok()).toBeTruthy();
  await expect(page.getByText('Product restored.')).toBeVisible();

  await page.getByLabel('Show:').selectOption('all');
  const restoredRow = page.locator('.data-table tbody tr').filter({ hasText: productTitle });
  await openRowActions(restoredRow);
  await restoredRow.getByRole('button', { name: 'Edit' }).click();
  const hsnField = page.getByLabel('HSN code (4, 6, or 8 digits)');
  await hsnField.fill('12345');
  expect(await hsnField.evaluate((element) => (element as HTMLInputElement).validity.patternMismatch)).toBe(true);
  await page.getByRole('button', { name: 'Save Product' }).click();
  await expect(page.getByRole('heading', { name: 'Edit Product', exact: true })).toBeVisible();

  await hsnField.fill('1234');
  await page.getByLabel('GST rate (%)').fill('18');
  const productUpdateResponse = page.waitForResponse((response) =>
    response.request().method() === 'PUT' && /\/api\/v1\/admin\/products\/\d+$/.test(response.url()));
  await page.getByRole('button', { name: 'Save Product' }).click();
  const productUpdate = await productUpdateResponse;
  expect(productUpdate.ok()).toBeTruthy();
  expect(productUpdate.request().postDataJSON()).toMatchObject({ gstRatePercent: 18, hsnCode: '1234' });

  const updatedRow = page.locator('.data-table tbody tr').filter({ hasText: productTitle });
  await openRowActions(updatedRow);
  await updatedRow.getByRole('button', { name: /Edit product/ }).click();
  await page.getByLabel('HSN code (4, 6, or 8 digits)').fill('');
  const clearHsnResponse = page.waitForResponse((response) =>
    response.request().method() === 'PUT' && /\/api\/v1\/admin\/products\/\d+$/.test(response.url()));
  await page.getByRole('button', { name: 'Save Product' }).click();
  const clearedHsn = await clearHsnResponse;
  expect(clearedHsn.ok(), await clearedHsn.text()).toBeTruthy();
  expect(clearedHsn.request().postDataJSON()).toMatchObject({ hsnCode: '' });
  const productId = Number(clearedHsn.url().match(/\/products\/(\d+)$/)?.[1]);
  expect(Number.isInteger(productId)).toBe(true);
  const persistedProduct = await page.evaluate(async (id) => {
    const response = await fetch(`/api/v1/products/${id}`);
    return { ok: response.ok, body: await response.json() };
  }, productId);
  expect(persistedProduct.ok).toBeTruthy();
  expect(persistedProduct.body.data.hsnCode == null).toBe(true);

  await page.goto('/admin/customers');
  await expect(page.getByRole('heading', { name: /User accounts/i })).toBeVisible();
  const buyerRow = page.locator('.data-table tbody tr').filter({ hasText: 'buyer@amazonmvp.com' });
  for (let pageIndex = 0; pageIndex < 20 && await buyerRow.count() === 0; pageIndex += 1) {
    const nextPage = page.getByRole('button', { name: 'Next' });
    if (await nextPage.isDisabled()) break;
    await nextPage.click();
  }
  await expect(buyerRow).toBeVisible();
});

test('administrator creates a catalog product that is readable from the storefront API', async ({ page }) => {
  await signInWithDemoOtp(page, 'admin');
  await page.goto('/admin');
  await page.goto('/admin/products');
  await page.getByRole('button', { name: 'Add product', exact: true }).click();
  await expect(page.getByRole('heading', { name: 'Create New Product' })).toBeVisible();
  const suffix = Date.now();
  const sku = `PW-${suffix}`;
  const title = `Playwright Catalog ${suffix}`;
  await page.getByLabel('SKU').fill(sku);
  await page.getByLabel('Title', { exact: true }).fill(title);
  await page.getByLabel('Price (INR)').fill('199.50');
  await page.getByLabel('MRP (INR)').fill('249.50');
  await page.getByRole('spinbutton', { name: 'Stock' }).fill('12');
  await page.getByLabel('GST rate (%)').fill('18');
  await page.getByLabel('Description', { exact: true }).fill('Created and verified by the live admin storefront test.');
  const createResponse = page.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/admin/products'));
  await page.getByRole('button', { name: 'Save Product' }).click();
  const response = await createResponse;
  expect(response.status(), await response.text()).toBe(201);
  const created = (await response.json()).data;
  expect(created).toMatchObject({ sku, title, stockQuantity: 12, gstRatePercent: 18 });
  await expect(page.locator('.data-table tbody tr').filter({ hasText: sku })).toBeVisible();

  const storefrontProduct = await page.evaluate(async (id) => {
    const result = await fetch(`/api/v1/products/${id}`);
    return { ok: result.ok, body: await result.json() };
  }, created.id);
  expect(storefrontProduct.ok).toBeTruthy();
  expect(storefrontProduct.body.data).toMatchObject({ id: created.id, sku, title, active: true });

  const archiveResponse = page.waitForResponse((candidate) => candidate.url().includes(`/api/v1/admin/products/${created.id}`));
  const createdRow = page.locator('.data-table tbody tr').filter({ hasText: sku });
  await openRowActions(createdRow);
  await createdRow.getByRole('button', { name: /Archive product/ }).click();
  await confirmAdminAction(page, 'Archive product', 'Archive');
  const archiveResult = await archiveResponse;
  expect(archiveResult.request().method()).toBe('DELETE');
  expect(archiveResult.ok()).toBeTruthy();
});

test('buyer can search the live catalog and manage cart quantity boundaries', async ({ page }) => {
  await signInWithDemoOtp(page, 'buyer');
  await clearBuyerCart(page);
  await page.goto('/');

  const firstCard = page.locator('.product-card').first();
  await expect(firstCard).toBeVisible();
  const productTitle = (await firstCard.locator('.product-title').innerText()).trim();
  await page.getByRole('searchbox', { name: 'Search products' }).fill(productTitle);
  await page.getByRole('button', { name: 'Search', exact: true }).click();
  await expect(page.locator('.product-card .product-title', { hasText: productTitle }).first()).toBeVisible();

  await page.getByRole('searchbox', { name: 'Search products' }).fill('no-such-product-playwright-9f2c');
  await page.getByRole('button', { name: 'Search', exact: true }).click();
  await expect(page.getByRole('heading', { name: 'No products found' })).toBeVisible();
  await page.getByRole('button', { name: 'Clear filters' }).click();

  const availableProduct = await firstAvailableCard(page);
  await expect(availableProduct).toBeVisible();
  const cartTitle = (await availableProduct.locator('.product-title').innerText()).trim();
  const addToCartResponse = page.waitForResponse((response) =>
    response.request().method() === 'POST' && response.url().endsWith('/api/v1/cart/items'));
  await availableProduct.getByRole('button', { name: /Add .* to bag/ }).click();
  expect((await addToCartResponse).ok()).toBeTruthy();
  await page.goto('/cart');

  const cartRow = page.locator('.cart-row').filter({ hasText: cartTitle });
  await expect(cartRow).toBeVisible();

  const increaseResponse = page.waitForResponse((response) =>
    response.request().method() === 'PUT' && /\/api\/v1\/cart\/items\/\d+$/.test(response.url()));
  await cartRow.getByRole('button', { name: /Increase quantity of/ }).click();
  expect((await increaseResponse).ok()).toBeTruthy();
  await expect(cartRow.locator('.qty-value')).toHaveText('2');

  const decreaseResponse = page.waitForResponse((response) =>
    response.request().method() === 'PUT' && /\/api\/v1\/cart\/items\/\d+$/.test(response.url()));
  await cartRow.getByRole('button', { name: /Decrease quantity of/ }).click();
  expect((await decreaseResponse).ok()).toBeTruthy();
  await expect(cartRow.locator('.qty-value')).toHaveText('1');

  const deleteResponse = page.waitForResponse((response) =>
    response.request().method() === 'DELETE' && /\/api\/v1\/cart\/items\/\d+$/.test(response.url()));
  await cartRow.getByRole('button', { name: 'Remove' }).click();
  expect((await deleteResponse).ok()).toBeTruthy();
  await expect(page.getByRole('heading', { name: 'Your cart is empty' })).toBeVisible();
});

test('guest cart persists locally and merges exactly once after sign-in', async ({ page }) => {
  await page.goto('/');
  await page.evaluate(() => localStorage.removeItem('amazon_mvp_guest_cart'));
  await page.reload();

  const firstAvailableProduct = await firstAvailableCard(page);
  const title = (await firstAvailableProduct.locator('.product-title').innerText()).trim();
  await firstAvailableProduct.getByRole('button', { name: /Add .* to bag/ }).click();
  await expect(page.getByRole('button', { name: 'Open bag, 1 items' })).toBeVisible();
  await expect.poll(() => page.evaluate(() => localStorage.getItem('amazon_mvp_guest_cart')))
    .toContain('"quantity":1');

  const mergeResponse = page.waitForResponse((response) =>
    response.request().method() === 'POST' && response.url().endsWith('/api/v1/cart/merge'));
  await signInWithDemoOtp(page, 'buyer');
  expect((await mergeResponse).ok()).toBeTruthy();
  await expect.poll(() => page.evaluate(() => localStorage.getItem('amazon_mvp_guest_cart')))
    .toContain('"items":[]');
  await page.goto('/cart');
  await expect(page.locator('.cart-row').filter({ hasText: title })).toBeVisible();
});

test('login rejects invalid credentials without entering the authenticated shell', async ({ page }) => {
  await page.goto('/auth/login');
  await page.getByLabel('Email').fill('buyer@amazonmvp.com');
  await page.getByLabel('Password').fill('DefinitelyWrong123!');
  await page.getByRole('button', { name: 'Sign in' }).click();

  await expect(page.getByRole('alert')).toBeVisible();
  await expect(page.getByRole('dialog', { name: 'Two-Step Verification (2FA)' })).toBeHidden();
  await expect(page).toHaveURL(/\/auth\/login/);
});

test('anonymous and customer sessions cannot enter admin operations, and signup completes 2FA', async ({ page }) => {
  await page.goto('/admin');
  await expect(page).toHaveURL(/\/auth\/login/);

  const email = `pw-${Date.now()}@example.com`;
  await page.getByRole('tab', { name: 'Create Account' }).click();
  await page.getByLabel('Full Name').fill('Playwright New Customer');
  await page.getByLabel('Email', { exact: true }).fill(email);
  await page.getByLabel('Password (min 8 characters)').fill('Playwright-Password-123!');
  const consent = page.getByRole('checkbox');
  expect(await consent.evaluate((element) => (element as HTMLInputElement).validity.valueMissing)).toBe(true);
  await page.getByRole('button', { name: 'Create account' }).click();
  await expect(page.getByRole('tab', { name: 'Create Account' })).toHaveAttribute('aria-selected', 'true');
  await consent.check();
  const signupResponse = page.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/auth/signup'));
  await page.getByRole('button', { name: 'Create account' }).click();
  expect((await signupResponse).status()).toBe(201);

  await page.getByLabel('Email', { exact: true }).fill(email);
  await page.getByLabel('Password').fill('Playwright-Password-123!');
  await page.getByRole('button', { name: 'Sign in' }).click();
  const otpDialog = page.getByRole('dialog', { name: 'Two-Step Verification (2FA)' });
  await expect(otpDialog).toBeVisible();
  await otpDialog.getByLabel('6-Digit OTP').fill('000000');
  const rejectedOtp = page.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/auth/verify-2fa'));
  await otpDialog.getByRole('button', { name: 'Verify & Sign In' }).click();
  expect((await rejectedOtp).status()).toBeGreaterThanOrEqual(400);
  await expect(page.getByRole('alert')).toBeVisible();

  const resendResponse = page.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/auth/resend-2fa'));
  await otpDialog.getByRole('button', { name: 'Resend OTP' }).click();
  expect((await resendResponse).ok()).toBeTruthy();
  await otpDialog.getByRole('button', { name: 'Use Demo OTP' }).click();
  const verifyResponse = page.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/auth/verify-2fa'));
  await otpDialog.getByRole('button', { name: 'Verify & Sign In' }).click();
  expect((await verifyResponse).ok()).toBeTruthy();
  await expect(otpDialog).toBeHidden();

  await page.goto('/admin');
  await expect(page).not.toHaveURL(/\/admin/);
  await expect(page.getByRole('heading', { name: 'Overview' })).toBeHidden();
  await signOutFromHeader(page);
  await page.goto('/orders');
  await expect(page).toHaveURL(/\/auth\/login/);
});

test('buyer can add and remove wishlist items, move them through cart, and submit a product review', async ({ page }) => {
  await registerAndSignInCustomer(page);
  await clearBuyerCart(page);
  await page.goto('/');
  const product = await firstAvailableCard(page);
  const title = (await product.locator('.product-title').innerText()).trim();
  const productUrl = await product.locator('.product-title').getAttribute('href');
  expect(productUrl).toBeTruthy();
  const productId = Number(productUrl!.split('/').pop());

  const addWishlistResponse = page.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/wishlist'));
  await product.getByRole('button', { name: /Save .* to wishlist/ }).click();
  expect((await addWishlistResponse).ok()).toBeTruthy();
  await page.goto('/cart');
  const savedItem = page.locator('.wishlist-card').filter({ hasText: title });
  await expect(savedItem).toBeVisible();

  const moveResponse = page.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith(`/api/v1/wishlist/${productId}/move-to-cart`));
  await savedItem.getByRole('button', { name: 'Move to Cart' }).click();
  expect((await moveResponse).ok()).toBeTruthy();
  const cartItem = page.locator('.cart-row').filter({ hasText: title });
  await expect(cartItem).toBeVisible();
  const saveLaterResponse = page.waitForResponse((response) => response.request().method() === 'POST' && /\/api\/v1\/cart\/save-for-later\/\d+$/.test(response.url()));
  await cartItem.getByRole('button', { name: 'Save for later' }).click();
  expect((await saveLaterResponse).ok()).toBeTruthy();
  await expect(page.locator('.cart-row').filter({ hasText: title })).toHaveCount(0);
  const savedAgain = page.locator('.wishlist-card').filter({ hasText: title });
  await expect(savedAgain).toBeVisible();
  const removeResponse = page.waitForResponse((response) => response.request().method() === 'DELETE' && response.url().endsWith(`/api/v1/wishlist/${productId}`));
  await savedAgain.getByRole('button', { name: 'Remove' }).click();
  expect((await removeResponse).ok()).toBeTruthy();
  await expect(page.locator('.wishlist-card').filter({ hasText: title })).toHaveCount(0);

  await page.goto(`/products/${productId}`);
  await page.getByRole('tab', { name: /Reviews/ }).click();
  const reviewHeadline = `Playwright review ${Date.now()}`;
  await page.getByLabel('Headline').fill(reviewHeadline);
  await page.getByRole('textbox', { name: 'Review' }).fill('End-to-end browser verified review content.');
  const reviewResponse = page.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith(`/api/v1/products/${productId}/reviews`));
  await page.getByRole('button', { name: /Submit review/i }).click();
  const createReview = await reviewResponse;
  expect(createReview.status()).toBe(201);
  const createdReview = (await createReview.json()).data;
  await expect(page.getByRole('heading', { name: reviewHeadline })).toBeVisible();
  await page.reload();
  await page.getByRole('tab', { name: /Reviews/ }).click();
  await expect(page.getByRole('heading', { name: reviewHeadline })).toBeVisible();

  const reviewCard = page.locator('.review-item').filter({ hasText: reviewHeadline });
  await reviewCard.getByRole('button', { name: 'Edit review' }).click();
  const editForm = reviewCard.locator('.review-edit-form');
  const updatedHeadline = `${reviewHeadline} updated`;
  await editForm.getByLabel('Headline').fill(updatedHeadline);
  await editForm.getByLabel('Review').fill('Edited by the owner through the product detail page.');
  const editRating = editForm.getByLabel('Rating (1 to 5)');
  await editRating.fill('6');
  expect(await editRating.evaluate((element) => (element as HTMLInputElement).validity.rangeOverflow)).toBe(true);
  await editRating.fill('4');
  const updateReviewPromise = page.waitForResponse((response) => response.request().method() === 'PUT' && response.url().endsWith(`/api/v1/reviews/${createdReview.id}`));
  await editForm.getByRole('button', { name: 'Save changes' }).click();
  expect((await updateReviewPromise).ok()).toBeTruthy();
  await expect(page.getByRole('heading', { name: updatedHeadline })).toBeVisible();

  page.once('dialog', (dialog) => dialog.accept());
  const deleteReviewPromise = page.waitForResponse((response) => response.request().method() === 'DELETE' && response.url().endsWith(`/api/v1/reviews/${createdReview.id}`));
  await page.locator('.review-item').filter({ hasText: updatedHeadline }).getByRole('button', { name: 'Delete review' }).click();
  expect((await deleteReviewPromise).ok()).toBeTruthy();
  await expect(page.locator('.review-item').filter({ hasText: updatedHeadline })).toHaveCount(0);
});

test('buyer payment failure can be retried and the successful card payment keeps the chosen delivery address', async ({ page }) => {
  await signInWithDemoOtp(page, 'buyer');
  await clearBuyerCart(page);
  await page.goto('/');
  const product = await firstAvailableCard(page);
  const title = (await product.locator('.product-title').innerText()).trim();
  const addResponse = page.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/cart/items'));
  await product.getByRole('button', { name: /Add .* to bag/ }).click();
  expect((await addResponse).ok()).toBeTruthy();

  await page.goto('/checkout');
  await page.getByRole('button', { name: /Add new address/i }).click();
  const recipient = `PW Recipient ${Date.now()}`;
  await page.getByLabel('Full Name', { exact: true }).fill(recipient);
  await page.getByLabel('Phone', { exact: true }).fill('+919876543212');
  await page.getByLabel('Address Line 1').fill('88 Playwright Test Road');
  await page.getByLabel('City').fill('Pune');
  await page.getByLabel('State').fill('Maharashtra');
  await page.getByLabel('Postal Code').fill('411001');
  const addressResponse = page.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/addresses'));
  await page.getByRole('button', { name: /Use this address/i }).click();
  expect((await addressResponse).status()).toBe(201);
  await expect(page.getByRole('radio', { name: new RegExp(recipient) })).toBeChecked();

  await page.getByRole('button', { name: 'Continue to payment' }).click();
  await page.getByLabel(/last four digits/i).fill('4242');

  const orderPromise = page.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/orders'));
  const firstPaymentPromise = page.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/payments/initiate'));
  await page.getByRole('button', { name: 'Review order' }).click();
  await page.getByRole('button', { name: /Continue to secure payment|Place order/ }).click();
  const [orderResponse, firstPaymentResponse] = await Promise.all([orderPromise, firstPaymentPromise]);
  expect(orderResponse.status()).toBe(201);
  expect(firstPaymentResponse.status()).toBe(201);
  const order = (await orderResponse.json()).data;
  const gateway = page.getByRole('dialog', { name: 'Demo Payment Gateway' });
  await expect(gateway).toBeVisible();
  await page.getByText('Demo payment outcomes').click();
  const failedConfirm = page.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/payments/confirm'));
  await page.getByRole('button', { name: 'Decline test payment' }).click();
  const failedPayment = await failedConfirm;
  expect(failedPayment.ok(), JSON.stringify({ request: failedPayment.request().postDataJSON(), response: await failedPayment.text() })).toBeTruthy();
  const failedPaymentBody = await failedPayment.json();
  expect(failedPaymentBody.data.status).toBe('FAILED');
  await expect(page.getByRole('alert')).toBeVisible();

  const retryPaymentPromise = page.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/payments/initiate'));
  await page.getByRole('button', { name: 'Retry Payment' }).click();
  const retryPaymentResponse = await retryPaymentPromise;
  expect(retryPaymentResponse.status()).toBe(201);
  const retryPayment = (await retryPaymentResponse.json()).data;
  expect(retryPayment.transactionId).not.toBe(failedPaymentBody.data.transactionId);
  await page.getByText('Demo payment outcomes').click();
  const successConfirm = page.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/payments/confirm'));
  await page.getByRole('button', { name: 'Approve test payment' }).click();
  const successfulPayment = await successConfirm;
  const successfulPaymentBody = await successfulPayment.json();
  expect(successfulPayment.ok(), JSON.stringify(successfulPaymentBody)).toBeTruthy();
  await expect(page).toHaveURL(new RegExp(`/orders\\?highlightOrderId=${order.id}`));
  const orderDetails = page.getByRole('region', { name: `Order ${order.orderNumber}` });
  await expect(orderDetails).toContainText('PAID');
  await expect(orderDetails).toContainText(title);
  await expect(orderDetails).toContainText(recipient);
  await expect(orderDetails).toContainText('88 Playwright Test Road');
  const paymentBody = successfulPaymentBody.data;
  expect(paymentBody.transactionId).toBe(retryPayment.transactionId);
  expect(paymentBody.status).toBe('SUCCEEDED');

  const cancelResponsePromise = page.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith(`/api/v1/orders/${order.id}/cancel`));
  await orderDetails.getByRole('button', { name: 'Cancel Order' }).click();
  const cancelResponse = await cancelResponsePromise;
  expect(cancelResponse.ok(), await cancelResponse.text()).toBeTruthy();
  await expect(orderDetails).toContainText('CANCELLED');
  const paymentState = await page.evaluate(async (transactionId) => {
    const token = localStorage.getItem('amazon_mvp_access_token');
    const response = await fetch(`/api/v1/payments/${transactionId}`, {
      headers: token ? { Authorization: `Bearer ${token}` } : {}
    });
    return { ok: response.ok, body: await response.json() };
  }, retryPayment.transactionId);
  expect(paymentState.ok).toBeTruthy();
  expect(paymentState.body.data.status).toBe('REFUND_INITIATED');
});

for (const method of ['UPI', 'NetBanking'] as const) {
  test(`buyer can complete a simulated ${method} payment with the issued OTP`, async ({ page }) => {
    await signInWithDemoOtp(page, 'buyer');
    await clearBuyerCart(page);
    await page.goto('/');
    const product = await firstAvailableCard(page);
    const title = (await product.locator('.product-title').innerText()).trim();
    const addResponse = page.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/cart/items'));
    await product.getByRole('button', { name: /Add .* to bag/ }).click();
    expect((await addResponse).ok()).toBeTruthy();
    await page.goto('/checkout');
    await page.getByRole('button', { name: 'Continue to payment' }).click();
    await page.getByRole('radio', { name: method === 'UPI' ? 'UPI' : 'Net banking' }).check();
    if (method === 'UPI') {
      await page.getByLabel('UPI ID').fill('playwright@okaxis');
    }

    const orderPromise = page.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/orders'));
    const paymentPromise = page.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/payments/initiate'));
    await page.getByRole('button', { name: 'Review order' }).click();
    await page.getByRole('button', { name: /Continue to secure payment|Place order/ }).click();
    const [orderResponse, paymentResponse] = await Promise.all([orderPromise, paymentPromise]);
    expect(orderResponse.status()).toBe(201);
    expect(paymentResponse.status()).toBe(201);
    const payment = (await paymentResponse.json()).data;
    expect(payment.paymentMethod).toBe(method === 'UPI' ? 'UPI' : 'NET_BANKING');

    const gateway = page.getByRole('dialog', { name: 'Demo Payment Gateway' });
    await gateway.getByRole('button', { name: 'Use Demo OTP' }).click();
    const confirmationPromise = page.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/payments/confirm'));
    await gateway.getByRole('button', { name: 'Verify & Complete Payment' }).click();
    const confirmation = await confirmationPromise;
    const confirmationBody = await confirmation.json();
    expect(confirmation.ok(), JSON.stringify(confirmationBody)).toBeTruthy();
    const settled = confirmationBody.data;
    expect(settled.status).toBe('SUCCEEDED');
    const createdOrder = (await orderResponse.json()).data;
    await expect(page).toHaveURL(new RegExp(`/orders\\?highlightOrderId=${createdOrder.id}`));
    const orderDetails = page.getByRole('region', { name: `Order ${createdOrder.orderNumber}` });
    await expect(orderDetails).toContainText('PAID');
    await expect(orderDetails).toContainText(title);
  });
}

test('buyer completes a COD order, sees the saved order, and cancels it', async ({ page }) => {
  await signInWithDemoOtp(page, 'buyer');
  await clearBuyerCart(page);
  await page.goto('/');
  const product = await firstAvailableCard(page);
  await expect(product).toBeVisible();
  const title = (await product.locator('.product-title').innerText()).trim();
  const addToCartResponse = page.waitForResponse((response) =>
    response.request().method() === 'POST' && response.url().endsWith('/api/v1/cart/items'));
  await product.getByRole('button', { name: /Add .* to bag/ }).click();
  expect((await addToCartResponse).ok()).toBeTruthy();

  await page.goto('/checkout');
  await expect(page.getByRole('heading', { name: /Checkout/ })).toBeVisible();
  await expect(page.locator('input[name="selectedAddress"]:checked')).toHaveCount(1);
  await page.getByRole('button', { name: 'Continue to payment' }).click();
  await page.getByRole('radio', { name: 'Cash on delivery' }).check();

  const orderResponse = page.waitForResponse((response) =>
    response.request().method() === 'POST' && response.url().endsWith('/api/v1/orders'));
  await page.getByRole('button', { name: 'Review order' }).click();
  await page.getByRole('button', { name: /Continue to secure payment|Place order/ }).click();
  const createdOrder = await orderResponse;
  expect(createdOrder.status(), await createdOrder.text()).toBeLessThan(400);

  await expect(page).toHaveURL(/\/orders\?highlightOrderId=/);
  const orderDetails = page.getByRole('region', { name: new RegExp('^Order AMZ-') });
  await expect(orderDetails).toContainText('CONFIRMED');
  await expect(orderDetails).toContainText(title);
  const statusHistory = orderDetails.getByRole('list', { name: 'Order status history' });
  await expect(statusHistory).toContainText('PAYMENT PENDING');
  await expect(statusHistory).toContainText('CONFIRMED');
  const orderId = new URL(page.url()).searchParams.get('highlightOrderId');
  expect(orderId).toBeTruthy();
  const invoiceResponse = page.waitForResponse((response) =>
    response.request().method() === 'GET' && response.url().endsWith(`/api/v1/invoices/${orderId}/pdf`));
  const invoiceDownload = page.waitForEvent('download');
  await orderDetails.getByRole('button', { name: 'Download GST Invoice (PDF)' }).click();
  const [pdfResponse, download] = await Promise.all([invoiceResponse, invoiceDownload]);
  expect(pdfResponse.ok()).toBeTruthy();
  expect(pdfResponse.headers()['content-type']).toContain('application/pdf');
  expect(download.suggestedFilename()).toMatch(/^invoice-AMZ-/);

  const cancelResponse = page.waitForResponse((response) =>
    response.request().method() === 'POST' && /\/api\/v1\/orders\/\d+\/cancel$/.test(response.url()));
  await orderDetails.getByRole('button', { name: 'Cancel Order' }).click();
  expect((await cancelResponse).ok()).toBeTruthy();
  await expect(orderDetails).toContainText('CANCELLED');
  await expect(statusHistory).toContainText('CANCELLED');
});

test('administrator reconciles cash for a delivered COD order', async ({ browser }) => {
  const buyerContext = await browser.newContext();
  const buyerPage = await buyerContext.newPage();
  await signInWithDemoOtp(buyerPage, 'buyer');
  await clearBuyerCart(buyerPage);
  await buyerPage.goto('/');
  const product = await firstAvailableCard(buyerPage);
  await expect(product).toBeVisible();
  const addResponse = buyerPage.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/cart/items'));
  await product.getByRole('button', { name: /Add .* to bag/ }).click();
  expect((await addResponse).ok()).toBeTruthy();
  await buyerPage.goto('/checkout');
  await buyerPage.getByRole('button', { name: 'Continue to payment' }).click();
  await buyerPage.getByRole('radio', { name: 'Cash on delivery' }).check();
  const orderResponsePromise = buyerPage.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/orders'));
  await buyerPage.getByRole('button', { name: 'Review order' }).click();
  await buyerPage.getByRole('button', { name: /Continue to secure payment|Place order/ }).click();
  const orderResponse = await orderResponsePromise;
  expect(orderResponse.ok(), await orderResponse.text()).toBeTruthy();
  const order = (await orderResponse.json()).data;

  const adminContext = await browser.newContext();
  const adminPage = await adminContext.newPage();
  await signInWithDemoOtp(adminPage, 'admin');
  await adminPage.goto('/admin');
  await adminPage.goto('/admin/orders');
  const row = adminPage.locator('.data-table tbody tr').filter({ hasText: order.orderNumber });
  await expect(row).toBeVisible();
  await expect(row).toContainText('COD');
  let orderDrawer = await openOrderDrawer(adminPage, row);
  let statusSelect = orderDrawer.getByLabel(`Update status for order ${order.orderNumber}`);
  const shippedResponse = adminPage.waitForResponse((response) => response.request().method() === 'PATCH' && response.url().endsWith(`/api/v1/admin/orders/${order.id}/status`));
  await statusSelect.selectOption('SHIPPED');
  expect((await shippedResponse).ok()).toBeTruthy();
  await orderDrawer.getByRole('button', { name: 'Close' }).click();
  orderDrawer = await openOrderDrawer(adminPage, row);
  statusSelect = orderDrawer.getByLabel(`Update status for order ${order.orderNumber}`);
  const deliveredResponse = adminPage.waitForResponse((response) => response.request().method() === 'PATCH' && response.url().endsWith(`/api/v1/admin/orders/${order.id}/status`));
  await statusSelect.selectOption('DELIVERED');
  expect((await deliveredResponse).ok()).toBeTruthy();
  await orderDrawer.getByRole('button', { name: 'Close' }).click();
  await adminPage.getByLabel('Filter:').selectOption('SHIPPED');
  await expect(row).toHaveCount(0);
  await adminPage.getByLabel('Filter:').selectOption('DELIVERED');
  await expect(row).toBeVisible();
  const reference = `PW-POD-${Date.now()}`;
  orderDrawer = await openOrderDrawer(adminPage, row);
  await orderDrawer.getByLabel('Receipt reference').fill(reference);
  const collectionResponse = adminPage.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith(`/api/v1/admin/orders/${order.id}/cod-collection`));
  await orderDrawer.getByRole('button', { name: 'Record cash collected' }).click();
  expect((await collectionResponse).ok()).toBeTruthy();
  await expect(adminPage.getByText(new RegExp(`COD collection recorded for ${order.orderNumber}`))).toBeVisible();
  await expect(row).toContainText('COLLECTED');
  await orderDrawer.getByRole('button', { name: 'Close' }).click();
  await buyerContext.close();
  await adminContext.close();
});

test('shopper can request forgot-password and validate reset-password error handling', async ({ page }) => {
  await page.goto('/auth/login');
  await page.getByRole('button', { name: 'Forgot password?' }).click();
  await expect(page.getByRole('heading', { name: 'Reset your password' })).toBeVisible();

  await page.getByLabel('Account Email').fill('buyer@amazonmvp.com');
  const forgotResponse = page.waitForResponse(
    (response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/auth/forgot-password')
  );
  await page.getByRole('button', { name: 'Send reset instructions' }).click();
  expect((await forgotResponse).status()).toBe(200);
  await expect(page.getByRole('status')).toContainText('password reset instructions have been sent');

  await page.getByRole('button', { name: 'Have a reset token?' }).click();
  await expect(page.getByRole('heading', { name: 'Choose a new password' })).toBeVisible();

  await page.getByLabel('Reset Token').fill('invalid-reset-token-123456');
  await page.getByLabel('New Password (min 8 characters)').fill('NewPlaywright@123');
  await page.getByLabel('Confirm New Password').fill('NewPlaywright@123');
  const resetResponse = page.waitForResponse(
    (response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/auth/reset-password')
  );
  await page.getByRole('button', { name: 'Update password' }).click();
  expect((await resetResponse).status()).toBe(400);
  await expect(page.getByRole('alert')).toContainText('Invalid or expired password reset token');
});

test('authenticated customer can change password on account page and sign in with new password', async ({ page }) => {
  const email = `pw-changepass-${Date.now()}@example.com`;
  const initialPassword = 'Playwright-Password-123!';
  const updatedPassword = 'Playwright-Updated-456!';

  await page.goto('/auth/login');
  await page.getByRole('tab', { name: 'Create Account' }).click();
  await page.getByLabel('Full Name').fill('Playwright Password User');
  await page.getByLabel('Email', { exact: true }).fill(email);
  await page.getByLabel('Password (min 8 characters)').fill(initialPassword);
  await page.getByRole('checkbox').check();
  const signupResponse = page.waitForResponse(
    (response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/auth/signup')
  );
  await page.getByRole('button', { name: 'Create account' }).click();
  expect((await signupResponse).status()).toBe(201);

  await page.getByLabel('Email', { exact: true }).fill(email);
  await page.getByLabel('Password').fill(initialPassword);
  await page.getByRole('button', { name: 'Sign in' }).click();
  const dialog = page.getByRole('dialog', { name: 'Two-Step Verification (2FA)' });
  await expect(dialog).toBeVisible();
  await dialog.getByRole('button', { name: 'Use Demo OTP' }).click();
  await dialog.getByRole('button', { name: 'Verify & Sign In' }).click();
  await expect(dialog).toBeHidden();

  await page.goto('/account');
  await expect(page.getByRole('heading', { name: 'Change password' })).toBeVisible();

  await page.getByLabel('Current password').fill('WrongPassword@123');
  await page.getByLabel('New password (min 8 characters)').fill(updatedPassword);
  await page.getByLabel('Confirm new password').fill(updatedPassword);
  const wrongPassResponse = page.waitForResponse(
    (response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/users/me/change-password')
  );
  await page.getByRole('button', { name: 'Update password' }).click();
  expect((await wrongPassResponse).status()).toBe(401);
  await expect(page.getByRole('alert')).toContainText('Current password is incorrect');

  await page.getByLabel('Current password').fill(initialPassword);
  await page.getByLabel('New password (min 8 characters)').fill(updatedPassword);
  await page.getByLabel('Confirm new password').fill(updatedPassword);
  const changePassResponse = page.waitForResponse(
    (response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/users/me/change-password')
  );
  await page.getByRole('button', { name: 'Update password' }).click();
  expect((await changePassResponse).status()).toBe(200);
  await expect(page.getByText('Password updated successfully.').first()).toBeVisible();

  await signOutFromHeader(page);
  await page.goto('/auth/login');
  await page.getByLabel('Email', { exact: true }).fill(email);
  await page.getByLabel('Password').fill(updatedPassword);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByRole('dialog', { name: 'Two-Step Verification (2FA)' })).toBeVisible();
});

test('admin ships order with tracking details and customer sees tracking and notification', async ({ browser }) => {
  const buyerContext = await browser.newContext();
  const buyerPage = await buyerContext.newPage();
  await signInWithDemoOtp(buyerPage, 'buyer');
  await clearBuyerCart(buyerPage);
  await buyerPage.goto('/');
  const product = await firstAvailableCard(buyerPage);
  await expect(product).toBeVisible();
  const addResponse = buyerPage.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/cart/items'));
  await product.getByRole('button', { name: /Add .* to bag/ }).click();
  expect((await addResponse).ok()).toBeTruthy();

  await buyerPage.goto('/checkout');
  await buyerPage.getByRole('button', { name: 'Continue to payment' }).click();
  await buyerPage.getByRole('radio', { name: 'Cash on delivery' }).check();
  const orderResponsePromise = buyerPage.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/orders'));
  await buyerPage.getByRole('button', { name: 'Review order' }).click();
  await buyerPage.getByRole('button', { name: /Continue to secure payment|Place order/ }).click();
  const orderResponse = await orderResponsePromise;
  expect(orderResponse.ok(), await orderResponse.text()).toBeTruthy();
  const order = (await orderResponse.json()).data;

  const adminContext = await browser.newContext();
  const adminPage = await adminContext.newPage();
  await signInWithDemoOtp(adminPage, 'admin');
  await adminPage.goto('/admin');
  await adminPage.goto('/admin/orders');
  const row = adminPage.locator('.data-table tbody tr').filter({ hasText: order.orderNumber });
  await expect(row).toBeVisible();

  const orderDrawer = await openOrderDrawer(adminPage, row);
  await orderDrawer.getByLabel('Shipping carrier').fill('BlueDart');
  await orderDrawer.getByLabel('Tracking number').fill('BD-2026-7788');
  await orderDrawer.getByLabel('Tracking URL').fill('https://track.bluedart.example/BD-2026-7788');
  const shippedResponse = adminPage.waitForResponse((response) => response.request().method() === 'PATCH' && response.url().endsWith(`/api/v1/admin/orders/${order.id}/status`));
  await orderDrawer.getByLabel(`Update status for order ${order.orderNumber}`).selectOption('SHIPPED');
  expect((await shippedResponse).ok()).toBeTruthy();
  await expect(row).toContainText('BlueDart · BD-2026-7788');

  await buyerPage.goto(`/orders?highlightOrderId=${order.id}`);
  const trackingCard = buyerPage.getByLabel('Shipment tracking details');
  await expect(trackingCard).toBeVisible();
  await expect(trackingCard).toContainText('BlueDart');
  await expect(trackingCard).toContainText('BD-2026-7788');
  await expect(trackingCard.getByRole('link', { name: 'Track Package' })).toHaveAttribute(
    'href',
    'https://track.bluedart.example/BD-2026-7788'
  );

  await buyerPage.goto('/account');
  await expect(buyerPage.getByRole('heading', { name: 'Order notifications' })).toBeVisible();
  await expect(buyerPage.getByText(`Order ${order.orderNumber} shipped`)).toBeVisible();

  await buyerContext.close();
  await adminContext.close();
});

test('admin creates coupon and buyer applies it on checkout for a discounted order', async ({ browser }) => {
  const couponCode = `PWFLAT${Date.now() % 100000}`;

  const adminContext = await browser.newContext();
  const adminPage = await adminContext.newPage();
  await signInWithDemoOtp(adminPage, 'admin');
  await adminPage.goto('/admin');
  await adminPage.goto('/admin/coupons');
  await adminPage.getByRole('button', { name: 'Add coupon', exact: true }).click();

  await adminPage.getByLabel('Coupon Code').fill(couponCode);
  await adminPage.getByLabel('Discount Type').selectOption('FIXED');
  await adminPage.getByLabel('Discount Value').fill('100');
  await adminPage.getByLabel('Min Subtotal (INR)').fill('100');
  await adminPage.getByLabel('Description').fill('Playwright flat Rs. 100 off');

  const createCouponRes = adminPage.waitForResponse(
    (response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/admin/coupons')
  );
  await adminPage.getByRole('button', { name: /Create coupon|Save coupon/i }).click();
  expect((await createCouponRes).status()).toBe(201);
  await expect(adminPage.locator('.data-table').getByText(couponCode)).toBeVisible();
  await adminContext.close();

  const buyerContext = await browser.newContext();
  const buyerPage = await buyerContext.newPage();
  await signInWithDemoOtp(buyerPage, 'buyer');
  await clearBuyerCart(buyerPage);
  await buyerPage.goto('/');
  const product = await firstAvailableCard(buyerPage);
  await expect(product).toBeVisible();
  const addResponse = buyerPage.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/cart/items'));
  await product.getByRole('button', { name: /Add .* to bag/ }).click();
  expect((await addResponse).ok()).toBeTruthy();

  await buyerPage.goto('/checkout');
  await buyerPage.getByLabel('Promo code').fill(couponCode);
  const quoteResponse = buyerPage.waitForResponse(
    (response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/orders/quote')
  );
  await buyerPage.getByRole('button', { name: 'Apply' }).click();
  expect((await quoteResponse).status()).toBe(200);
  await expect(buyerPage.getByText(`Promo (${couponCode}):`)).toBeVisible();

  await buyerPage.getByRole('button', { name: 'Continue to payment' }).click();
  await buyerPage.getByRole('radio', { name: 'Cash on delivery' }).check();
  const orderResponsePromise = buyerPage.waitForResponse(
    (response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/orders')
  );
  await buyerPage.getByRole('button', { name: 'Review order' }).click();
  await buyerPage.getByRole('button', { name: /Continue to secure payment|Place order/ }).click();
  expect((await orderResponsePromise).status()).toBe(201);

  await expect(buyerPage).toHaveURL(/\/orders\?highlightOrderId=/);
  await expect(buyerPage.getByText(`Promo (${couponCode}):`)).toBeVisible();
  await buyerContext.close();
});

test('buyer requests return on delivered order and admin completes restock and refund', async ({ browser }) => {
  const buyerContext = await browser.newContext();
  const buyerPage = await buyerContext.newPage();
  await signInWithDemoOtp(buyerPage, 'buyer');
  await clearBuyerCart(buyerPage);
  await buyerPage.goto('/');
  const product = await firstAvailableCard(buyerPage);
  await expect(product).toBeVisible();
  const addResponse = buyerPage.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/cart/items'));
  await product.getByRole('button', { name: /Add .* to bag/ }).click();
  expect((await addResponse).ok()).toBeTruthy();

  await buyerPage.goto('/checkout');
  await buyerPage.getByRole('button', { name: 'Continue to payment' }).click();
  await buyerPage.getByRole('radio', { name: 'Cash on delivery' }).check();
  const orderResponsePromise = buyerPage.waitForResponse((response) => response.request().method() === 'POST' && response.url().endsWith('/api/v1/orders'));
  await buyerPage.getByRole('button', { name: 'Review order' }).click();
  await buyerPage.getByRole('button', { name: /Continue to secure payment|Place order/ }).click();
  const orderResponse = await orderResponsePromise;
  expect(orderResponse.status()).toBe(201);
  const order = (await orderResponse.json()).data;

  const adminContext = await browser.newContext();
  const adminPage = await adminContext.newPage();
  await signInWithDemoOtp(adminPage, 'admin');
  await adminPage.goto('/admin');
  await adminPage.goto('/admin/orders');
  const orderRow = adminPage.locator('.data-table tbody tr').filter({ hasText: order.orderNumber });
  await expect(orderRow).toBeVisible();
  let orderDrawer = await openOrderDrawer(adminPage, orderRow);
  const shipRes = adminPage.waitForResponse((r) => r.request().method() === 'PATCH' && r.url().endsWith(`/api/v1/admin/orders/${order.id}/status`));
  await orderDrawer.getByLabel(`Update status for order ${order.orderNumber}`).selectOption('SHIPPED');
  expect((await shipRes).ok()).toBeTruthy();
  await orderDrawer.getByRole('button', { name: 'Close' }).click();
  orderDrawer = await openOrderDrawer(adminPage, orderRow);
  const deliverRes = adminPage.waitForResponse((r) => r.request().method() === 'PATCH' && r.url().endsWith(`/api/v1/admin/orders/${order.id}/status`));
  await orderDrawer.getByLabel(`Update status for order ${order.orderNumber}`).selectOption('DELIVERED');
  expect((await deliverRes).ok()).toBeTruthy();
  await orderDrawer.getByRole('button', { name: 'Close' }).click();

  await buyerPage.goto(`/orders?highlightOrderId=${order.id}`);
  await buyerPage.getByRole('button', { name: 'Request Return / Exchange' }).click();
  await buyerPage.getByLabel('Reason').fill('Playwright defective item return');
  const returnCreateRes = buyerPage.waitForResponse((r) => r.request().method() === 'POST' && r.url().endsWith(`/api/v1/orders/${order.id}/returns`));
  await buyerPage.getByRole('button', { name: 'Submit Return Request' }).click();
  const returnCreated = await returnCreateRes;
  expect(returnCreated.status()).toBe(201);
  const ret = (await returnCreated.json()).data;
  await expect(buyerPage.getByText(ret.returnNumber)).toBeVisible();

  await adminPage.goto('/admin/returns');
  const retRow = adminPage.locator('.data-table tbody tr').filter({ hasText: ret.returnNumber });
  await expect(retRow).toBeVisible();
  await openRowActions(retRow);
  await retRow.getByRole('button', { name: 'Approve' }).click();
  await expect(retRow).toContainText('APPROVED');
  await openRowActions(retRow);
  await retRow.getByRole('button', { name: 'Mark Received & Restock' }).click();
  await expect(retRow).toContainText('RECEIVED');
  await expect(retRow).toContainText('Restocked');
  await openRowActions(retRow);
  await retRow.getByRole('button', { name: 'Complete Refund' }).click();
  await expect(retRow).toContainText('REFUNDED');

  await buyerPage.reload();
  await expect(buyerPage.getByText('REFUNDED')).toBeVisible();
  await buyerContext.close();
  await adminContext.close();
});

test('admin records inventory audit adjustment and moderates customer review visibility', async ({ browser }) => {
  const adminContext = await browser.newContext();
  const adminPage = await adminContext.newPage();
  await signInWithDemoOtp(adminPage, 'admin');
  await adminPage.goto('/admin');

  await adminPage.goto('/admin/inventory-ledger');
  const auditNote = `PW Audit Restock ${Date.now()}`;
  await adminPage.getByRole('button', { name: 'Record adjustment' }).click();
  await adminPage.getByRole('dialog', { name: 'Record stock adjustment' }).getByLabel('Product').selectOption({ index: 1 });
  await adminPage.getByLabel('Reason code').selectOption('RESTOCK');
  await adminPage.getByLabel('Quantity delta').fill('3');
  await adminPage.getByLabel('Audit note (optional)').fill(auditNote);
  const adjustRes = adminPage.waitForResponse(
    (r) => r.request().method() === 'POST' && /\/api\/v1\/admin\/products\/\d+\/inventory-adjustments$/.test(r.url())
  );
  await adminPage.getByRole('button', { name: 'Record stock adjustment' }).click();
  expect((await adjustRes).status()).toBe(201);
  const auditRow = adminPage.locator('#admin-panel-inventory-audit .data-table tbody tr').filter({ hasText: auditNote });
  await expect(auditRow).toBeVisible();
  await expect(auditRow).toContainText('+3');
  await expect(auditRow).toContainText('RESTOCK');

  const buyerContext = await browser.newContext();
  const buyerPage = await buyerContext.newPage();
  await registerAndSignInCustomer(buyerPage);
  await buyerPage.goto('/');
  const firstProductLink = buyerPage.locator('.product-card a').first();
  await expect(firstProductLink).toBeVisible();
  await firstProductLink.click();
  await expect(buyerPage).toHaveURL(/\/products\/\d+/);
  const productUrl = buyerPage.url();
  await buyerPage.getByRole('tab', { name: /Reviews/ }).click();

  const reviewHeadline = `PW Review ${Date.now()}`;
  await buyerPage.getByLabel('Headline').fill(reviewHeadline);
  await buyerPage.getByLabel('Review', { exact: true }).fill('Playwright end-to-end review moderation check.');
  const reviewPostRes = buyerPage.waitForResponse(
    (r) => r.request().method() === 'POST' && /\/api\/v1\/products\/\d+\/reviews$/.test(r.url())
  );
  await buyerPage.getByRole('button', { name: /Submit review/i }).click();
  expect((await reviewPostRes).status()).toBe(201);
  await expect(buyerPage.getByText(reviewHeadline)).toBeVisible();

  await adminPage.goto('/admin/reviews');
  const reviewRow = adminPage.locator('#admin-panel-reviews .data-table tbody tr').filter({ hasText: reviewHeadline });
  await expect(reviewRow).toBeVisible();
  await openRowActions(reviewRow);
  await reviewRow.getByPlaceholder('Moderation reason').fill('Playwright policy moderation');
  const hideRes = adminPage.waitForResponse(
    (r) => r.request().method() === 'PATCH' && /\/api\/v1\/admin\/reviews\/\d+\/moderation$/.test(r.url())
  );
  await reviewRow.getByRole('button', { name: 'Hide review' }).click();
  await confirmAdminAction(adminPage, 'Hide review', 'Hide review');
  expect((await hideRes).status()).toBe(200);
  await expect(reviewRow).toContainText('Hidden');

  await buyerPage.goto(productUrl);
  await buyerPage.getByRole('tab', { name: /Reviews/ }).click();
  await expect(buyerPage.getByText(reviewHeadline)).toBeHidden();

  const restoreRes = adminPage.waitForResponse(
    (r) => r.request().method() === 'PATCH' && /\/api\/v1\/admin\/reviews\/\d+\/moderation$/.test(r.url())
  );
  await openRowActions(reviewRow);
  await reviewRow.getByRole('button', { name: 'Restore review' }).click();
  expect((await restoreRes).status()).toBe(200);
  await expect(reviewRow).toContainText('Visible');

  await buyerPage.goto(productUrl);
  await buyerPage.getByRole('tab', { name: /Reviews/ }).click();
  await expect(buyerPage.getByText(reviewHeadline)).toBeVisible();

  await buyerContext.close();
  await adminContext.close();
});

test('customer opens support ticket and completes threaded triage and resolution with admin', async ({ browser }) => {
  const buyerContext = await browser.newContext();
  const buyerPage = await buyerContext.newPage();
  await registerAndSignInCustomer(buyerPage);
  await buyerPage.goto('/account');

  const ticketSubject = `PW Ticket ${Date.now()}`;
  await buyerPage.getByRole('button', { name: 'New support ticket', exact: true }).click();
  await buyerPage.getByLabel('Ticket category').selectOption('PAYMENT_ISSUE');
  await buyerPage.getByLabel('Ticket priority').selectOption('HIGH');
  await buyerPage.getByLabel('Ticket subject').fill(ticketSubject);
  await buyerPage.getByLabel('Ticket message').fill('Playwright support ticket initial message');
  const createTicketRes = buyerPage.waitForResponse(
    (r) => r.request().method() === 'POST' && r.url().endsWith('/api/v1/tickets')
  );
  await buyerPage.getByRole('button', { name: 'Submit support ticket' }).click();
  expect((await createTicketRes).status()).toBe(201);
  const ticketThread = buyerPage.getByLabel('Selected support ticket thread');
  await expect(ticketThread).toContainText(ticketSubject);
  await expect(ticketThread).toContainText('Open');

  const adminContext = await browser.newContext();
  const adminPage = await adminContext.newPage();
  await signInWithDemoOtp(adminPage, 'admin');
  await adminPage.goto('/admin');
  await adminPage.goto('/admin/support-tickets');

  const ticketRow = adminPage.locator('#admin-panel-tickets .data-table tbody tr').filter({ hasText: ticketSubject });
  await expect(ticketRow).toBeVisible();
  await openRowActions(ticketRow);
  await ticketRow.getByRole('button', { name: 'Open ticket' }).click();
  const adminTriage = adminPage.getByLabel('Selected support ticket triage');
  await expect(adminTriage).toContainText('Playwright support ticket initial message');

  await adminTriage.getByLabel('Admin reply').fill('Playwright admin triage response');
  const adminReplyRes = adminPage.waitForResponse(
    (r) => r.request().method() === 'POST' && /\/api\/v1\/admin\/tickets\/\d+\/messages$/.test(r.url())
  );
  await adminTriage.getByRole('button', { name: 'Send admin reply' }).click();
  expect((await adminReplyRes).status()).toBe(201);
  await expect(adminTriage).toContainText('WAITING_ON_CUSTOMER');

  await buyerPage.reload();
  const buyerRow = buyerPage.locator('.saved-address').filter({ hasText: ticketSubject });
  await expect(buyerRow).toBeVisible();
  await buyerRow.getByRole('button', { name: 'View thread' }).click();
  await expect(ticketThread).toContainText('Playwright admin triage response');
  await ticketThread.getByLabel('Reply message').fill('Playwright customer follow-up');
  const buyerReplyRes = buyerPage.waitForResponse(
    (r) => r.request().method() === 'POST' && /\/api\/v1\/tickets\/\d+\/messages$/.test(r.url())
  );
  await ticketThread.getByRole('button', { name: 'Send reply' }).click();
  expect((await buyerReplyRes).status()).toBe(201);
  await expect(ticketThread).toContainText('In progress');

  await adminTriage.getByLabel('Ticket status').selectOption('RESOLVED');
  await adminTriage.getByLabel('Resolution note').fill('Playwright resolved');
  const updateRes = adminPage.waitForResponse(
    (r) => r.request().method() === 'PATCH' && /\/api\/v1\/admin\/tickets\/\d+$/.test(r.url())
  );
  await adminTriage.getByRole('button', { name: 'Update ticket status' }).click();
  expect((await updateRes).status()).toBe(200);
  await expect(adminTriage).toContainText('RESOLVED');

  const closeRes = buyerPage.waitForResponse(
    (r) => r.request().method() === 'PATCH' && /\/api\/v1\/tickets\/\d+\/close$/.test(r.url())
  );
  await ticketThread.getByRole('button', { name: 'Close ticket' }).click();
  expect((await closeRes).status()).toBe(200);
  await expect(ticketThread).toContainText('Closed');

  await buyerContext.close();
  await adminContext.close();
});
