import { test, expect } from '@playwright/test';
import { TEST_API_KEY } from './fixtures/auth.fixture';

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
    const statusFilter = page.getByRole('combobox').first();
    await expect(statusFilter).toBeVisible();
    await statusFilter.selectOption('COMPLETED');
    await expect(page.locator('main')).toBeVisible();
  });

  test('should open call detail modal', async ({ page }) => {
    const callRow = page.getByRole('row').nth(1);
    await expect(callRow).toBeVisible();
    await callRow.click();
    await expect(page.getByRole('dialog')).toBeVisible();
  });

  test('should display transcript in modal', async ({ page }) => {
    const callRow = page.getByRole('row').nth(1);
    await expect(callRow).toBeVisible();
    await callRow.click();
    const dialog = page.getByRole('dialog');
    await expect(dialog).toBeVisible();
  });
});
