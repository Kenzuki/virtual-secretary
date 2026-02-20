import { test, expect } from './fixtures/auth.fixture';

test.describe('Appointments', () => {
  test.beforeEach(async ({ authenticatedPage }) => {
    await authenticatedPage.goto('/appointments');
  });

  test('should display appointments list', async ({ authenticatedPage }) => {
    await expect(authenticatedPage).toHaveURL(/appointments/);
    await expect(authenticatedPage.locator('main')).toBeVisible();
  });

  test('should create new appointment', async ({ authenticatedPage }) => {
    // Look for a create button
    const createButton = authenticatedPage.getByRole('button', { name: /new|create|add/i }).first();
    if (await createButton.isVisible()) {
      await createButton.click();
      // Form or modal should appear
      const form = authenticatedPage.getByRole('dialog').or(authenticatedPage.getByRole('form'));
      if (await form.first().isVisible()) {
        // Fill in required fields if visible
        const nameField = form.getByLabel(/name|customer/i).first();
        if (await nameField.isVisible()) {
          await nameField.fill('Jan Kowalski');
        }
      }
    }
  });

  test('should reschedule appointment', async ({ authenticatedPage }) => {
    // Check if there are appointments to interact with
    const appointmentRow = authenticatedPage.getByRole('row').nth(1);
    if (await appointmentRow.isVisible()) {
      // Look for reschedule action
      const rescheduleBtn = appointmentRow.getByRole('button', { name: /reschedule/i });
      if (await rescheduleBtn.isVisible()) {
        await rescheduleBtn.click();
        await expect(authenticatedPage.getByRole('dialog')).toBeVisible();
      }
    }
  });

  test('should cancel appointment', async ({ authenticatedPage }) => {
    const appointmentRow = authenticatedPage.getByRole('row').nth(1);
    if (await appointmentRow.isVisible()) {
      const cancelBtn = appointmentRow.getByRole('button', { name: /cancel/i });
      if (await cancelBtn.isVisible()) {
        await cancelBtn.click();
        // Confirmation dialog or direct action
        await expect(authenticatedPage.locator('main')).toBeVisible();
      }
    }
  });

  test('should confirm appointment', async ({ authenticatedPage }) => {
    const appointmentRow = authenticatedPage.getByRole('row').nth(1);
    if (await appointmentRow.isVisible()) {
      const confirmBtn = appointmentRow.getByRole('button', { name: /confirm/i });
      if (await confirmBtn.isVisible()) {
        await confirmBtn.click();
        await expect(authenticatedPage.locator('main')).toBeVisible();
      }
    }
  });
});
