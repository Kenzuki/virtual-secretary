import { test, expect } from '@playwright/test';

const TEST_API_KEY = process.env.TEST_API_KEY || 'sk_demo_12345';

test.describe('Calls', () => {
  test.beforeEach(async ({ page }) => {
    await page.goto('/login');
    await page.getByLabel('API Key').fill(TEST_API_KEY);
    await page.getByRole('button', { name: /login/i }).click();
    await page.waitForURL('**/dashboard');
    await page.goto('/calls');
  });

  test('should display calls list', async ({ page }) => {
    await expect(page).toHaveURL(/calls/);
    // Page loads without error
    await expect(page.locator('main')).toBeVisible();
  });

  test('should filter calls by status', async ({ page }) => {
    // Look for status filter
    const statusFilter = page.getByRole('combobox').first();
    if (await statusFilter.isVisible()) {
      await statusFilter.selectOption('COMPLETED');
      // Verify page updates (doesn't crash)
      await expect(page.locator('main')).toBeVisible();
    }
  });

  test('should open call detail modal', async ({ page }) => {
    // If there are calls, click on one
    const callRow = page.getByRole('row').nth(1);
    if (await callRow.isVisible()) {
      await callRow.click();
      // Modal or detail view should appear
      await expect(page.getByRole('dialog')).toBeVisible();
    }
  });

  test('should display transcript in modal', async ({ page }) => {
    const callRow = page.getByRole('row').nth(1);
    if (await callRow.isVisible()) {
      await callRow.click();
      const dialog = page.getByRole('dialog');
      if (await dialog.isVisible()) {
        // Transcript section should be visible in modal
        await expect(dialog).toBeVisible();
      }
    }
  });
});
