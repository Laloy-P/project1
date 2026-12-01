import { defineConfig, devices } from '@playwright/test';

/**
 * Runs against the application already started with `docker compose up`.
 * E2E_BASE_URL points elsewhere, e.g. a second stack on another port.
 */
export default defineConfig({
  testDir: './tests',
  timeout: 60_000,
  forbidOnly: !!process.env.CI,
  reporter: [['list'], ['html', { open: 'never' }]],
  use: {
    baseURL: process.env.E2E_BASE_URL ?? 'http://localhost:8000',
    locale: 'fr-FR',
    trace: 'retain-on-failure',
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
});
