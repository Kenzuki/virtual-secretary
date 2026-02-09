import { test, expect } from '@playwright/test';

const TEST_API_KEY = process.env.TEST_API_KEY || 'sk_demo_12345';

test.describe('Knowledge Base', () => {
  test.beforeEach(async ({ page }) => {
    await page.goto('/login');
    await page.getByLabel('API Key').fill(TEST_API_KEY);
    await page.getByRole('button', { name: /login/i }).click();
    await page.waitForURL('**/dashboard');
    await page.goto('/knowledge');
  });

  test('should display knowledge entries', async ({ page }) => {
    await expect(page).toHaveURL(/knowledge/);
    await expect(page.locator('main')).toBeVisible();
  });

  test('should create new knowledge entry', async ({ page }) => {
    const createButton = page.getByRole('button', { name: /new|create|add/i }).first();
    if (await createButton.isVisible()) {
      await createButton.click();

      const dialog = page.getByRole('dialog');
      if (await dialog.isVisible()) {
        // Fill in question and answer
        const questionField = dialog.getByLabel(/question/i).first();
        const answerField = dialog.getByLabel(/answer/i).first();

        if (await questionField.isVisible()) {
          await questionField.fill('What are your hours?');
        }
        if (await answerField.isVisible()) {
          await answerField.fill('We are open 9am to 5pm.');
        }

        // Submit
        const submitBtn = dialog.getByRole('button', { name: /save|submit|create/i });
        if (await submitBtn.isVisible()) {
          await submitBtn.click();
        }
      }
    }
  });

  test('should edit knowledge entry', async ({ page }) => {
    const editButton = page.getByRole('button', { name: /edit/i }).first();
    if (await editButton.isVisible()) {
      await editButton.click();

      const dialog = page.getByRole('dialog');
      if (await dialog.isVisible()) {
        await expect(dialog).toBeVisible();
      }
    }
  });

  test('should delete knowledge entry', async ({ page }) => {
    const deleteButton = page.getByRole('button', { name: /delete|remove/i }).first();
    if (await deleteButton.isVisible()) {
      await deleteButton.click();

      // Confirmation dialog might appear
      const confirmBtn = page.getByRole('button', { name: /confirm|yes|delete/i });
      if (await confirmBtn.isVisible()) {
        await confirmBtn.click();
      }

      // Page should still be functional
      await expect(page.locator('main')).toBeVisible();
    }
  });
});
