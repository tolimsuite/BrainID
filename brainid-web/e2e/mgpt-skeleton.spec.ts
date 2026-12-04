import { expect, test, type Page } from '@playwright/test';

const baseUrl = process.env.E2E_MGPT_BASE_URL;

async function signInThroughSso(page: Page) {
  await page.goto(baseUrl!);
  await expect(page).toHaveURL(/localhost:4200\/login/);
  await page.getByLabel('Username').fill('demo');
  await page.getByLabel('Password').fill('secret');
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page).toHaveURL(/localhost:4201\/dashboard$/);
}

test.describe('management console skeleton', () => {
  test.skip(!baseUrl, 'E2E_MGPT_BASE_URL is not configured');

  test('signs in through the SSO portal and opens a management module', async ({ page }) => {
    await signInThroughSso(page);
    await expect(page.getByRole('heading', { name: 'Dashboard' })).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-dashboard.png', fullPage: true });

    await page.locator('aside').getByRole('link', { name: 'Applications' }).click();
    await expect(page).toHaveURL(/\/applications$/);
    await expect(page.getByRole('heading', { name: 'Applications' })).toBeVisible();
    await expect(page.getByText('Module page to be implemented')).toBeVisible();

    await page.screenshot({ path: 'test-results/mgpt-skeleton.png', fullPage: true });

    await page.getByRole('button', { name: 'Sign out' }).click();
    await expect(page).toHaveURL(/localhost:4200\/login/);
  });

  test('opens the sidebar navigation on a narrow viewport', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await signInThroughSso(page);

    await expect(page.locator('aside')).toHaveClass(/-translate-x-full/);
    await page.getByRole('button', { name: 'Open navigation' }).click();
    await expect(page.locator('aside')).toHaveClass(/translate-x-0/);

    await page.locator('aside').getByRole('link', { name: 'Users' }).click();
    await expect(page).toHaveURL(/\/identity$/);
    await expect(page.locator('aside')).toHaveClass(/-translate-x-full/);
  });
});
