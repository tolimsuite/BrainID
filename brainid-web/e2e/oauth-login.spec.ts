import { expect, test, type Page } from '@playwright/test';

const oauthBaseUrl = process.env.E2E_BASE_URL;
const mgptBaseUrl = process.env.E2E_MGPT_BASE_URL ?? 'http://localhost:4201';
const ucBaseUrl = process.env.E2E_UC_BASE_URL ?? 'http://localhost:4202';

const UNTRUSTED_REDIRECT_MESSAGE =
  'The sign-in redirect address is not trusted. Start sign-in from your application again.';

function isUcUrl(url: URL): boolean {
  const uc = new URL(ucBaseUrl);
  return (
    url.origin === uc.origin &&
    (url.pathname === '/login/callback' || url.pathname === '/profile')
  );
}

async function disableRememberMe(page: Page) {
  await page.route('**/sign/login/remember', (route) =>
    route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({ code: 0, message: 'ok', data: null })
    })
  );
}

async function fillCredentials(page: Page, password = 'secret') {
  await page.getByLabel('Username').fill('demo');
  await page.getByLabel('Password', { exact: true }).fill(password);
}

test.describe('OAuth sign-in authentication', () => {
  test.beforeAll(() => {
    if (!oauthBaseUrl) {
      throw new Error(
        'E2E_BASE_URL is not configured; start the mock API and the OAuth dev server, then set it (for example http://localhost:4200)'
      );
    }
  });

  test('redirects to the user center when no redirect target is supplied', async ({
    page
  }) => {
    await page.goto(`${oauthBaseUrl}/login`);
    await expect(page.getByRole('heading', { name: 'Welcome to BrainID' })).toBeVisible();
    await expect(page.getByRole('tab', { name: 'Account' })).toBeVisible();

    await fillCredentials(page);
    await page.getByRole('button', { name: 'Sign in' }).click();

    await expect(page).toHaveURL((url) => isUcUrl(url));
  });

  test('keeps the sign-in form and shows the failure when credentials are rejected', async ({
    page
  }) => {
    await page.goto(`${oauthBaseUrl}/login`);
    await fillCredentials(page, 'wrong');

    await page.getByRole('button', { name: 'Sign in' }).click();

    await expect(page.locator('form').getByRole('alert')).toContainText(
      /Invalid username or password/
    );
    await expect(page).toHaveURL(/\/login$/);
    await expect(page.getByLabel('Username')).toHaveValue('demo');
  });

  test('asks for the second factor before completing sign-in', async ({ page }) => {
    await page.goto(`${oauthBaseUrl}/login`);
    const mfaRequest = page.waitForRequest((request) => request.url().includes('/sign/login/mfa'));

    await fillCredentials(page, 'mfa');
    await page.getByRole('button', { name: 'Sign in' }).click();

    await expect(page).toHaveURL(/\/login\/mfa$/);
    await expect(page.getByRole('heading', { name: 'Two-factor verification' })).toBeVisible();

    await page.getByLabel('Verification code').fill('123456');
    await page.getByRole('button', { name: 'Verify' }).click();

    const request = await mfaRequest;
    expect(request.postDataJSON()).toMatchObject({
      jwtToken: 'pending-token',
      otpCaptcha: '123456'
    });

    await expect(page).toHaveURL((url) => isUcUrl(url));
  });

  test('requests the server sign-out and confirms it without a local session', async ({ page }) => {
    await page.addInitScript(() => {
      localStorage.clear();
      sessionStorage.clear();
    });
    const logoutRequests: string[] = [];
    page.on('request', (request) => {
      if (request.url().includes('/sign/logout')) {
        logoutRequests.push(request.method());
      }
    });

    await page.goto(`${oauthBaseUrl}/logout`);

    await expect(page).not.toHaveURL(/\/logout$/);
    expect(logoutRequests).toContain('GET');
  });

  test('rejects an untrusted redirect with the reason code and a persistent explanation', async ({
    page
  }) => {
    await disableRememberMe(page);
    await page.goto(
      `${oauthBaseUrl}/login?redirect_uri=${encodeURIComponent('https://evil.example.com/callback')}`
    );

    await fillCredentials(page);
    await page.getByRole('button', { name: 'Sign in' }).click();

    await expect(page).toHaveURL(/\/error\?/);
    const params = new URL(page.url()).searchParams;
    expect(params.get('code')).toBe('400');
    expect(params.get('reason')).toBe('untrustedRedirect');
    await expect(page.locator('main').getByText(UNTRUSTED_REDIRECT_MESSAGE)).toBeVisible();
    await expect(page.getByRole('button', { name: 'Back to sign in' })).toBeVisible();
  });

  test('hands off a trusted redirect to the management console', async ({ page }) => {
    await disableRememberMe(page);
    const target = new URL('/login/callback', mgptBaseUrl).toString();
    await page.goto(
      `${oauthBaseUrl}/login?redirect_uri=${encodeURIComponent(target)}&handoff=congress`
    );

    await fillCredentials(page);
    await page.getByRole('button', { name: 'Sign in' }).click();

    await expect(page).toHaveURL(`${mgptBaseUrl}/dashboard`);
    await expect(page.getByRole('heading', { name: 'Dashboard' })).toBeVisible();
  });
});
