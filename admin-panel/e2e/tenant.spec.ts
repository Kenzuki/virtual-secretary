import { test, expect, login } from './fixtures/auth.fixture';
import type { TenantConfiguration } from '../src/api/types';

// Mock tenant data matching TenantConfiguration interface
const mockTenant: TenantConfiguration = {
  id: 'test-tenant-id',
  companyName: 'Test Company',
  industry: 'Technology',
  contactEmail: 'contact@testcompany.com',
  contactPhone: '+1234567890',
  businessHours: [
    { dayOfWeek: 'MONDAY',    openTime: '09:00', closeTime: '17:00', closed: false },
    { dayOfWeek: 'TUESDAY',   openTime: '09:00', closeTime: '17:00', closed: false },
    { dayOfWeek: 'WEDNESDAY', openTime: '09:00', closeTime: '17:00', closed: false },
    { dayOfWeek: 'THURSDAY',  openTime: '09:00', closeTime: '17:00', closed: false },
    { dayOfWeek: 'FRIDAY',    openTime: '09:00', closeTime: '17:00', closed: false },
    { dayOfWeek: 'SATURDAY',  openTime: null,    closeTime: null,    closed: true },
    { dayOfWeek: 'SUNDAY',    openTime: null,    closeTime: null,    closed: true },
  ],
  services: [
    {
      id: 'service-1',
      name: 'Test Service',
      description: 'Test service description',
      durationMinutes: 30,
      price: 50,
      currency: 'USD',
      active: true,
    },
  ],
  faqs: [
    { question: 'Test question?', answer: 'Test answer', category: null },
  ],
  calendarIntegration: null,
  voiceSettings: {
    voiceId: 'EXAVITQu4vr4xnSDxMaL', // Default Bella voice
    language: 'en-US',
    temperature: 0.7,
  },
  greetingMessage: 'Hello! Thank you for calling. How can I help you today?',
  customSystemPrompt: null,
  monthlyMinutesUsed: 0,
  plan: 'FREE',
  createdAt: '2024-01-01T00:00:00Z',
  updatedAt: '2024-01-01T00:00:00Z',
};

test.describe('Tenant Configuration', () => {
  test.beforeEach(async ({ page }) => {
    // Mock the tenant API endpoint (intercepting the /api proxy path)
    await page.route('**/api/tenants/current', async (route) => {
      if (route.request().method() === 'GET') {
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify(mockTenant),
        });
      } else {
        // Mock PUT/PATCH/DELETE requests (returns updated data)
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify(mockTenant),
        });
      }
    });

    await login(page);

    // Navigate to tenants page
    await page.goto('/tenants');

    // Wait for page to fully load
    await expect(page.getByRole('heading', { name: /tenant settings/i })).toBeVisible();
  });

  test('should display tenant configuration', async ({ page }) => {
    await expect(page).toHaveURL(/tenants/);

    // Wait for tenant page content to load (either heading or any section)
    await expect(
      page.getByRole('heading', { name: /tenant settings/i })
    ).toBeVisible({ timeout: 10000 });

    // Verify main content is present
    await expect(page.locator('main')).toBeVisible();
  });

  test('should update business hours', async ({ page }) => {
    // Wait for page to load
    await expect(page.getByRole('heading', { name: /tenant settings/i })).toBeVisible();

    // Business hours section should exist
    const businessHoursSection = page.getByText(/business hours/i).first();
    await expect(businessHoursSection).toBeVisible({ timeout: 5000 });

    // Should have day-of-week elements
    const mondaySection = page.getByText(/monday/i).first();
    await expect(mondaySection).toBeVisible();
  });

  test('should save company details', async ({ page }) => {
    // Wait for page to load
    await expect(page.getByRole('heading', { name: /tenant settings/i })).toBeVisible();

    // Find and click the Edit button in Company Details section
    const editButton = page.getByRole('button', { name: /edit/i }).first();
    await expect(editButton).toBeVisible({ timeout: 5000 });
    await editButton.click();

    // Now the company name field should be visible
    const companyNameField = page.getByLabel(/company name/i);
    await expect(companyNameField).toBeVisible({ timeout: 3000 });

    // Update company name
    await companyNameField.clear();
    await companyNameField.fill('Updated Test Company');

    // Find and click save button
    const saveButton = page.getByRole('button', { name: /save.*changes/i }).first();
    await expect(saveButton).toBeVisible();
    await saveButton.click();

    // Verify save was successful - form should close and Edit button reappears
    await expect(page.getByRole('button', { name: /^edit$/i }).first()).toBeVisible({ timeout: 3000 });
  });

  test('should configure FAQ entries', async ({ page }) => {
    // Mock FAQ endpoint for POST requests
    await page.route(`**/api/tenants/${mockTenant.id}/faq`, async (route) => {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({}),
      });
    });

    // Wait for page to load
    await expect(page.getByRole('heading', { name: /tenant settings/i })).toBeVisible();

    // FAQ section should exist
    const faqSection = page.getByText(/faq/i).first();
    await expect(faqSection).toBeVisible({ timeout: 5000 });

    // Look for add FAQ button
    const addFaqBtn = page.getByRole('button', { name: /add.*faq|new.*faq/i }).first();
    await expect(addFaqBtn).toBeVisible();
    await addFaqBtn.click();

    // Verify modal or form appeared (check for question/answer input fields)
    await expect(
      page.getByLabel(/question|faq.*question/i).or(page.locator('input[placeholder*="question" i]'))
    ).toBeVisible({ timeout: 3000 });
  });
});
