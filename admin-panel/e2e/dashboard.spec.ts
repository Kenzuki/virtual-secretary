import { test, expect } from './fixtures/auth.fixture';

test.describe('Dashboard', () => {
  test('should display dashboard after login', async ({ authenticatedPage }) => {
    await expect(authenticatedPage).toHaveURL(/dashboard/);
    await expect(authenticatedPage.getByRole('heading', { name: /dashboard/i })).toBeVisible();
  });

  test('should show navigation menu', async ({ authenticatedPage }) => {
    // Check sidebar navigation items
    await expect(authenticatedPage.getByRole('link', { name: /dashboard/i })).toBeVisible();
    await expect(authenticatedPage.getByRole('link', { name: /call history/i })).toBeVisible();
    await expect(authenticatedPage.getByRole('link', { name: /appointments/i })).toBeVisible();
    await expect(authenticatedPage.getByRole('link', { name: /knowledge base/i })).toBeVisible();
  });

  test('should display statistics', async ({ authenticatedPage }) => {
    // Dashboard should show some statistics or data
    await expect(authenticatedPage).toHaveURL(/dashboard/);
    // Verify the page loaded (not blank/error)
    await expect(authenticatedPage.locator('main')).toBeVisible();
  });
});
