import { expect, test, type Page } from '@playwright/test';

const ucBaseUrl = process.env.E2E_UC_BASE_URL ?? 'http://localhost:4202';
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

async function signIn(page: Page) {
  await disableRememberMe(page);
  await page.goto(ucBaseUrl);
  await expect(page).toHaveURL(new RegExp(`${ssoBaseUrl}/login`));
  await page.getByLabel('Username').fill('demo');
  await page.getByLabel('Password').fill('secret');
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page).toHaveURL(`${ucBaseUrl}/profile`);
}

test.describe('user center', () => {
  test('redirects anonymous visitors to unified sign-in', async ({ page }) => {
    await page.goto(ucBaseUrl);

    await expect(page).toHaveURL(new RegExp(`${ssoBaseUrl}/login`));
  });

  test('signs in through SSO and opens the profile page', async ({ page }) => {
    await signIn(page);

    await expect(page.getByRole('heading', { name: /Profile|个人资料/ })).toBeVisible();
    await expect(page.getByLabel('Username')).toHaveValue('demo');
  });

  test('saves the profile', async ({ page }) => {
    await signIn(page);
    await page.getByLabel(/Display name|显示名称/).fill('演示账号');

    const saved = page.waitForResponse(
      (response) =>
        response.url().endsWith('/uc/profile') && response.request().method() === 'PUT'
    );
    await page.getByRole('button', { name: /Save|保存/ }).click();
    await expect(saved).resolves.toBeTruthy();
  });

  test('signs out through SSO and returns to sign-in', async ({ page }) => {
    await signIn(page);
    await page.getByRole('button', { name: /Sign out|退出登录/ }).click();

    await expect(page).toHaveURL(new RegExp(`${ssoBaseUrl}/logout`));
  });
});
