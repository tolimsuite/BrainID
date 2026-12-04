import { expect, test } from '@playwright/test';

test.describe('application shell', () => {
  test.beforeAll(() => {
    if (!process.env.E2E_BASE_URL) {
      throw new Error(
        'E2E_BASE_URL is not configured; start the dev server and set it (for example http://localhost:4200)'
      );
    }
  });

  test('loads the root document', async ({ page }) => {
    await page.goto('/');
    await expect(page.locator('body')).toBeVisible();
  });
});
