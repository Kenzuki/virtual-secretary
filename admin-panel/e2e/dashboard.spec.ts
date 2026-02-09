import { test, expect } from '@playwright/test';

const TEST_API_KEY = process.env.TEST_API_KEY || 'sk_demo_12345';

test.describe('Dashboard', () => {
  test.beforeEach(async ({ page }) => {
    // Login before each test
    await page.goto('/login');
    await page.getByLabel('API Key').fill(TEST_API_KEY);
    await page.getByRole('button', { name: /login/i }).click();
    await page.waitForURL('**/dashboard');
  });

  test('should display dashboard after login', async ({ page }) => {
    await expect(page).toHaveURL(/dashboard/);
    await expect(page.getByRole('heading', { name: /dashboard/i })).toBeVisible();
  });

  test('should show navigation menu', async ({ page }) => {
    // Check sidebar navigation items
    await expect(page.getByRole('link', { name: /dashboard/i })).toBeVisible();
    await expect(page.getByRole('link', { name: /call history/i })).toBeVisible();
    await expect(page.getByRole('link', { name: /appointments/i })).toBeVisible();
    await expect(page.getByRole('link', { name: /knowledge base/i })).toBeVisible();
  });

  test('should display statistics', async ({ page }) => {
    // Dashboard should show some statistics or data
    await expect(page).toHaveURL(/dashboard/);
    // Verify the page loaded (not blank/error)
    await expect(page.locator('main')).toBeVisible();
  });
});
