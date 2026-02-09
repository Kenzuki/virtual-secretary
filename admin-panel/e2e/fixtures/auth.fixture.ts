import { test as base, expect, Page } from '@playwright/test';

const TEST_API_KEY = process.env.TEST_API_KEY || 'sk_demo_12345';

/**
 * Extended test fixture with authentication helper.
 */
export const test = base.extend<{ authenticatedPage: Page }>({
  /**
   * Authenticated page - automatically logs in before each test.
   */
  authenticatedPage: async ({ page }, use) => {
    await login(page);
    await use(page);
  },
});

export { expect };

/**
 * Helper to perform login steps.
 */
export async function login(page: Page, apiKey?: string) {
  await page.goto('/login');
  await page.getByLabel('API Key').fill(apiKey ?? TEST_API_KEY);
  await page.getByRole('button', { name: /login/i }).click();
  await page.waitForURL('**/dashboard');
}
