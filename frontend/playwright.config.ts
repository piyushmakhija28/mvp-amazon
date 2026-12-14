import { defineConfig, devices } from '@playwright/test';

/** Fixture tests are isolated from the live-backend project. */
export default defineConfig({
  testDir: './e2e',
  fullyParallel: false,
  forbidOnly: Boolean(process.env['CI']),
  retries: 0,
  workers: 1,
  reporter: 'list',
  timeout: 45_000,
  projects: [
    { name: 'fixtures', testIgnore: '**/account-and-admin.spec.ts' },
    { name: 'live', testMatch: '**/account-and-admin.spec.ts', use: { trace: 'off', screenshot: 'off' } }
  ],
  webServer: {
    command: 'npm run start -- --host 127.0.0.1 --port 4200',
    url: 'http://127.0.0.1:4200',
    reuseExistingServer: true,
    timeout: 300_000
  },
  use: {
    baseURL: process.env['PLAYWRIGHT_BASE_URL'] ?? 'http://127.0.0.1:4200',
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
    ...devices['Desktop Chrome']
  }
});
