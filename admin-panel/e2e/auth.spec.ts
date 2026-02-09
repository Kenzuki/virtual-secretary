import { test, expect } from '@playwright/test';

const TEST_API_KEY = process.env.TEST_API_KEY || 'sk_demo_12345';

test.describe('Authentication', () => {
  test('should display login page', async ({ page }) => {
    await page.goto('/login');

    await expect(page).toHaveTitle(/Virtual Secretary/i);
    await expect(page.getByLabel('API Key')).toBeVisible();
    await expect(page.getByRole('button', { name: /login/i })).toBeVisible();
  });

  test('should login with valid API key', async ({ page }) => {
    await page.goto('/login');

    // Intercept the API call and return a successful response
    await page.route('**/api/tenants/current', async (route) => {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          id: 'test-tenant-id',
          name: 'Test Tenant',
          phoneNumber: '+1234567890',
          apiKey: TEST_API_KEY,
        }),
      });
    });

    await page.getByLabel('API Key').fill(TEST_API_KEY);
    await page.getByRole('button', { name: /login/i }).click();

    // Should redirect to dashboard after successful login
    await page.waitForURL('**/dashboard');
    await expect(page).toHaveURL(/dashboard/);
  });

  test('should reject invalid API key', async ({ page }) => {
    await page.goto('/login');

    // Intercept the API call and return an error without triggering redirect
    await page.route('**/api/tenants/current', async (route) => {
      // Fulfill with error response
      await route.fulfill({
        status: 400,
        contentType: 'application/json',
        body: JSON.stringify({ error: 'Invalid API key' }),
      });
    });

    await page.getByLabel('API Key').fill('sk_invalid_key_that_does_not_exist');
    await page.getByRole('button', { name: /login/i }).click();

    // Wait a bit for the error to be processed
    await page.waitForTimeout(500);

    // Should show error message
    await expect(page.getByText(/invalid api key/i)).toBeVisible();
    // Should stay on login page
    await expect(page).toHaveURL(/login/);
  });

  test('should redirect to login when not authenticated', async ({ page }) => {
    // Try to access protected route directly
    await page.goto('/dashboard');

    // Should redirect to login
    await expect(page).toHaveURL(/login/);
  });
});
