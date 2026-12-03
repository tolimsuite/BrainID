import { expect, test } from '@playwright/test';

test.describe('application shell', () => {
  test.skip(!process.env.E2E_BASE_URL, 'E2E_BASE_URL is not configured');

  test('loads the root document', async ({ page }) => {
    await page.goto('/');
    await expect(page.locator('body')).toBeVisible();
  });
});
