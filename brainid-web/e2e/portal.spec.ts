import { expect, test, type Page } from '@playwright/test';

const baseUrl = process.env.E2E_PORTAL_BASE_URL ?? 'http://localhost:4202';
const ssoBaseUrl = process.env.E2E_BASE_URL ?? 'http://localhost:4200';

async function disableRememberMe(page: Page) {
  await page.route('**/sign/login/remember', (route) =>
    route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({ code: 0, message: 'ok', data: null })
    })
  );
}

test.describe('application portal', () => {
  test('shows the portal to anonymous visitors with a sign-in entry', async ({ page }) => {
    await page.goto(baseUrl);

    await expect(
      page.getByRole('heading', { name: 'BrainID unified identity platform' })
    ).toBeVisible();
    await expect(page.getByRole('banner').getByRole('link', { name: 'Sign in' })).toBeVisible();
    await expect(page.getByRole('main').getByRole('link', { name: 'Sign in' })).toBeVisible();
    await expect(
      page.getByText('Manage identities, organizations, applications and access policies.')
    ).toBeVisible();
  });

  test('signs in through the portal and returns to the portal home', async ({ page }) => {
    await disableRememberMe(page);
    await page.goto(baseUrl);
    await page.getByRole('banner').getByRole('link', { name: 'Sign in' }).click();

    await expect(page).toHaveURL(new RegExp(`${ssoBaseUrl}/login`));
    await expect(page.getByLabel('Username')).toBeVisible();
    await expect(page.getByText('No remembered session')).toHaveCount(0);
    await page.getByLabel('Username').fill('demo');
    await page.getByLabel('Password').fill('secret');
    await page.getByRole('button', { name: 'Sign in' }).click();

    await expect(page).toHaveURL(`${baseUrl}/`);
    await expect(page.getByRole('heading', { name: 'Welcome back, 演示账号' })).toBeVisible();
    await expect(page.getByRole('button', { name: '演示账号' })).toBeVisible();
  });
});
