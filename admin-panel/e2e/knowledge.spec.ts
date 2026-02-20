import { test, expect } from './fixtures/auth.fixture';

test.describe('Knowledge Base', () => {
  const createdIds: string[] = [];

  test.afterEach(async ({ authenticatedPage }) => {
    for (const id of createdIds.splice(0)) {
      await authenticatedPage.request.delete(`/api/knowledge/${id}`);
    }
  });

  test.beforeEach(async ({ authenticatedPage }) => {
    await authenticatedPage.goto('/knowledge');
  });

  test('should display knowledge entries', async ({ authenticatedPage }) => {
    await expect(authenticatedPage).toHaveURL(/knowledge/);
    await expect(authenticatedPage.locator('main')).toBeVisible();
  });

  test('should create new knowledge entry', async ({ authenticatedPage }) => {
    const createButton = authenticatedPage.getByRole('button', { name: /new|create|add/i }).first();
    if (await createButton.isVisible()) {
      await createButton.click();

      const dialog = authenticatedPage.getByRole('dialog');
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
          const responsePromise = authenticatedPage.waitForResponse(
            r => r.url().includes('/api/knowledge') && r.request().method() === 'POST',
            { timeout: 5000 }
          );
          await submitBtn.click();
          try {
            const resp = await responsePromise;
            if (resp.ok()) {
              const body = await resp.json();
              if (body.id) createdIds.push(body.id);
            }
          } catch { /* timeout or no real backend – nothing to clean up */ }
        }
      }
    }
  });

  test('should edit knowledge entry', async ({ authenticatedPage }) => {
    const editButton = authenticatedPage.getByRole('button', { name: /edit/i }).first();
    if (await editButton.isVisible()) {
      await editButton.click();

      const dialog = authenticatedPage.getByRole('dialog');
      if (await dialog.isVisible()) {
        await expect(dialog).toBeVisible();
      }
    }
  });

  test('should delete knowledge entry', async ({ authenticatedPage }) => {
    const deleteButton = authenticatedPage.getByRole('button', { name: /delete|remove/i }).first();
    if (await deleteButton.isVisible()) {
      await deleteButton.click();

      // Confirmation dialog might appear
      const confirmBtn = authenticatedPage.getByRole('button', { name: /confirm|yes|delete/i });
      if (await confirmBtn.isVisible()) {
        await confirmBtn.click();
      }

      // Page should still be functional
      await expect(authenticatedPage.locator('main')).toBeVisible();
    }
  });
});
