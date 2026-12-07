import { expect, test } from '@playwright/test';

test.describe('application shell', () => {
  test('loads the root document', async ({ page }) => {
    await page.goto('/');
    await expect(page.locator('body')).toBeVisible();
  });
});
