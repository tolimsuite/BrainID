import { expect, test, type Page } from '@playwright/test';

const baseUrl = process.env.E2E_PORTAL_BASE_URL ?? 'http://localhost:4202';
const ssoBaseUrl = process.env.E2E_BASE_URL ?? 'http://localhost:4200';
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

test.describe('application portal', () => {
  test('shows the portal to anonymous visitors with a sign-in entry', async ({ page }) => {
    await page.goto(baseUrl);

    await expect(
      page.getByRole('heading', { name: 'BrainID unified identity platform' })
    ).toBeVisible();
    await expect(page.getByRole('banner').getByRole('link', { name: 'Sign in' })).toBeVisible();
    await expect(page.getByRole('main').getByRole('link', { name: 'Sign in' })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Platform capabilities' })).toBeVisible();
  });

  test('returns to the portal home when leaving the SSO sign-in page', async ({ page }) => {
    await page.goto(baseUrl);
    await page.getByRole('banner').getByRole('link', { name: 'Sign in' }).click();
    await expect(page).toHaveURL(new RegExp(`${ssoBaseUrl}/login`));

    await page.goBack();

    await expect(page).toHaveURL(`${baseUrl}/`);
    await expect(
      page.getByRole('heading', { name: 'BrainID unified identity platform' })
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

  test('signs in a non-administrator without exposing the management console', async ({ page }) => {
    await disableRememberMe(page);
    await page.goto(baseUrl);
    await page.getByRole('banner').getByRole('link', { name: 'Sign in' }).click();
    await page.getByLabel('Username').fill('user');
    await page.getByLabel('Password').fill('secret');
    await page.getByRole('button', { name: 'Sign in' }).click();

    await expect(page).toHaveURL(`${baseUrl}/`);
    await expect(page.getByRole('heading', { name: 'Welcome back, 演示账号' })).toBeVisible();
    await expect(page.getByText('No applications assigned')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Open management console' })).toHaveCount(0);
  });

  test('signs out through SSO and returns to the portal', async ({ page }) => {
    await disableRememberMe(page);
    let logoutRequests = 0;
    page.on('request', (request) => {
      if (request.url().includes('/sign/logout')) {
        logoutRequests += 1;
      }
    });

    await page.goto(baseUrl);
    await page.getByRole('banner').getByRole('link', { name: 'Sign in' }).click();
    await page.getByLabel('Username').fill('demo');
    await page.getByLabel('Password').fill('secret');
    await page.getByRole('button', { name: 'Sign in' }).click();
    await expect(page).toHaveURL(`${baseUrl}/`);

    await page.getByRole('button', { name: '演示账号' }).click();
    await page.getByRole('menuitem', { name: 'Sign out' }).click();

    await expect(page.getByRole('banner').getByRole('link', { name: 'Sign in' })).toBeVisible();
    expect(logoutRequests).toBeGreaterThan(0);
  });

  test('clears a stale portal session returned from SSO sign-out', async ({ page }) => {
    await page.addInitScript(() => {
      sessionStorage.setItem(
        'brainid.portal.session',
        JSON.stringify({
          accessToken: 'stale-access-token',
          refreshToken: 'stale-refresh-token',
          expiresAt: Date.now() + 60_000,
          authorities: ['ROLE_USER'],
          user: {
            id: 'demo',
            username: 'demo',
            displayName: '演示账号',
            instId: 'mock-inst'
          }
        })
      );
    });

    await page.goto(`${baseUrl}/?signedOut=1`);

    await expect(page.getByRole('banner').getByRole('link', { name: 'Sign in' })).toBeVisible();
    await expect(page.getByText('Welcome back, 演示账号')).toHaveCount(0);
    await expect
      .poll(() => page.evaluate(() => sessionStorage.getItem('brainid.portal.session')))
      .toBeNull();
    expect(new URL(page.url()).searchParams.has('signedOut')).toBe(false);
  });

  test('clears other open portal tabs when one tab completes sign-out', async ({ context }) => {
    const openTab = await context.newPage();
    await openTab.addInitScript(() => {
      sessionStorage.setItem(
        'brainid.portal.session',
        JSON.stringify({
          accessToken: 'stale-access-token',
          refreshToken: 'stale-refresh-token',
          expiresAt: Date.now() + 60_000,
          authorities: ['ROLE_USER'],
          user: {
            id: 'demo',
            username: 'demo',
            displayName: '演示账号',
            instId: 'mock-inst'
          }
        })
      );
    });
    await openTab.goto(baseUrl);
    await expect(openTab.getByRole('heading', { name: 'Welcome back, 演示账号' })).toBeVisible();

    const logoutTab = await context.newPage();
    await logoutTab.goto(`${baseUrl}/?signedOut=1`);

    await expect(openTab.getByRole('banner').getByRole('link', { name: 'Sign in' })).toBeVisible();
  });

  test('opens the management console without signing in again', async ({ page }) => {
    await disableRememberMe(page);
    await page.goto(baseUrl);
    await page.getByRole('banner').getByRole('link', { name: 'Sign in' }).click();
    await page.getByLabel('Username').fill('demo');
    await page.getByLabel('Password').fill('secret');
    await page.getByRole('button', { name: 'Sign in' }).click();

    await expect(page).toHaveURL(`${baseUrl}/`);
    await page.getByRole('button', { name: 'Open management console' }).click();

    await expect(page).toHaveURL(`${mgptBaseUrl}/dashboard`);
    await expect(page.getByRole('heading', { name: 'Dashboard' })).toBeVisible();
  });
});
