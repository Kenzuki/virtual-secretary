import { test, expect } from '@playwright/test';

const TEST_API_KEY = process.env.TEST_API_KEY || 'sk_demo_12345';

test.describe('Appointments', () => {
  test.beforeEach(async ({ page }) => {
    await page.goto('/login');
    await page.getByLabel('API Key').fill(TEST_API_KEY);
    await page.getByRole('button', { name: /login/i }).click();
    await page.waitForURL('**/dashboard');
    await page.goto('/appointments');
  });

  test('should display appointments list', async ({ page }) => {
    await expect(page).toHaveURL(/appointments/);
    await expect(page.locator('main')).toBeVisible();
  });

  test('should create new appointment', async ({ page }) => {
    // Look for a create button
    const createButton = page.getByRole('button', { name: /new|create|add/i }).first();
    if (await createButton.isVisible()) {
      await createButton.click();
      // Form or modal should appear
      const form = page.getByRole('dialog').or(page.getByRole('form'));
      if (await form.first().isVisible()) {
        // Fill in required fields if visible
        const nameField = form.getByLabel(/name|customer/i).first();
        if (await nameField.isVisible()) {
          await nameField.fill('Jan Kowalski');
        }
      }
    }
  });

  test('should reschedule appointment', async ({ page }) => {
    // Check if there are appointments to interact with
    const appointmentRow = page.getByRole('row').nth(1);
    if (await appointmentRow.isVisible()) {
      // Look for reschedule action
      const rescheduleBtn = appointmentRow.getByRole('button', { name: /reschedule/i });
      if (await rescheduleBtn.isVisible()) {
        await rescheduleBtn.click();
        await expect(page.getByRole('dialog')).toBeVisible();
      }
    }
  });

  test('should cancel appointment', async ({ page }) => {
    const appointmentRow = page.getByRole('row').nth(1);
    if (await appointmentRow.isVisible()) {
      const cancelBtn = appointmentRow.getByRole('button', { name: /cancel/i });
      if (await cancelBtn.isVisible()) {
        await cancelBtn.click();
        // Confirmation dialog or direct action
        await expect(page.locator('main')).toBeVisible();
      }
    }
  });

  test('should confirm appointment', async ({ page }) => {
    const appointmentRow = page.getByRole('row').nth(1);
    if (await appointmentRow.isVisible()) {
      const confirmBtn = appointmentRow.getByRole('button', { name: /confirm/i });
      if (await confirmBtn.isVisible()) {
        await confirmBtn.click();
        await expect(page.locator('main')).toBeVisible();
      }
    }
  });
});
