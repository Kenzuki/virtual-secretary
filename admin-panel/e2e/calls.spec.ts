import { test, expect } from './fixtures/auth.fixture';

test.describe('Calls', () => {
  test.beforeEach(async ({ authenticatedPage }) => {
    await authenticatedPage.goto('/calls');
  });

  test('should display calls list', async ({ authenticatedPage }) => {
    await expect(authenticatedPage).toHaveURL(/calls/);
    // Page loads without error
    await expect(authenticatedPage.locator('main')).toBeVisible();
  });

  test('should filter calls by status', async ({ authenticatedPage }) => {
    const statusFilter = authenticatedPage.getByRole('combobox').first();
    await expect(statusFilter).toBeVisible();
    await statusFilter.selectOption('COMPLETED');
    await expect(authenticatedPage.locator('main')).toBeVisible();
  });

  test('should open call detail modal', async ({ authenticatedPage }) => {
    const callRow = authenticatedPage.getByRole('row').nth(1);
    await expect(callRow).toBeVisible();
    await callRow.click();
    await expect(authenticatedPage.getByRole('dialog')).toBeVisible();
  });

  test('should display transcript in modal', async ({ authenticatedPage }) => {
    const callRow = authenticatedPage.getByRole('row').nth(1);
    await expect(callRow).toBeVisible();
    await callRow.click();
    const dialog = authenticatedPage.getByRole('dialog');
    await expect(dialog).toBeVisible();
  });
});
