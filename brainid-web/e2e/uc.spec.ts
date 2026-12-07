import { expect, test, type Page } from '@playwright/test';

const ucBaseUrl = process.env.E2E_UC_BASE_URL ?? 'http://localhost:4202';
const oauthBaseUrl = process.env.E2E_BASE_URL ?? 'http://localhost:4200';
const mgptBaseUrl = process.env.E2E_MGPT_BASE_URL ?? 'http://localhost:4201';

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
  await expect(page).toHaveURL(new RegExp(`${oauthBaseUrl}/login`));
  await page.getByLabel('Username').fill('demo');
  await page.getByLabel('Password', { exact: true }).fill('secret');
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page).toHaveURL(`${ucBaseUrl}/`);
}

test.describe('user center', () => {
  test('redirects anonymous visitors to unified sign-in', async ({ page }) => {
    await page.goto(ucBaseUrl);

    await expect(page).toHaveURL(new RegExp(`${oauthBaseUrl}/login`));
  });

  test('signs in through OAuth and opens the profile page', async ({ page }) => {
    await signIn(page);
    await page.goto(`${ucBaseUrl}/profile`);

    await expect(page.getByText(/^Profile$|^个人资料$/).first()).toBeVisible();
    await expect(page.getByLabel(/Username|用户名/)).toHaveValue('demo');
  });

  test('saves the profile', async ({ page }) => {
    await signIn(page);
    await page.goto(`${ucBaseUrl}/profile`);
    await page.getByLabel(/Display name|显示名称/).fill('演示账号');

    const saved = page.waitForResponse(
      (response) => response.url().endsWith('/uc/profile') && response.request().method() === 'PUT'
    );
    await page.getByRole('button', { name: /Save|保存/ }).click();
    await expect(saved).resolves.toBeTruthy();
  });

  test('shows linked social accounts from the mock api', async ({ page }) => {
    await signIn(page);
    await page.goto(`${ucBaseUrl}/socials`);

    await expect(page.getByText(/^Linked accounts$|^社交绑定$/).first()).toBeVisible();
    await expect(page.getByRole('button', { name: /WeCom|企业微信/ })).toBeVisible();
  });

  test('renders and approves an oauth authorization request', async ({ page }) => {
    await signIn(page);
    await page.goto(`${ucBaseUrl}/oauth2/approve?oauth_approval=mock-token`);

    await expect(page.getByText('Demo App')).toBeVisible();
    await expect(page.getByText('openid')).toBeVisible();
    await page.getByRole('button', { name: /Approve|同意授权/ }).click();
    await expect(page).toHaveURL(`${mgptBaseUrl}/done`);
  });

  test('signs out through OAuth and returns to sign-in', async ({ page }) => {
    await signIn(page);
    await page.getByRole('button', { name: /Sign out|退出登录/ }).click();

    await expect(page).toHaveURL(new RegExp(`${oauthBaseUrl}/logout`));
  });
});
