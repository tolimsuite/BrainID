import { expect, test, type Page } from '@playwright/test';

const oauthBaseUrl = process.env.E2E_BASE_URL;

function envelope(data: unknown): string {
  return JSON.stringify({ code: 0, message: 'ok', data });
}

function mockToken() {
  return {
    twoFactor: 0,
    ticket: 'mock-ticket',
    type: 'Bearer',
    token: 'mock-access-token',
    refresh_token: 'mock-refresh-token',
    expired: 3600,
    remeberMe: 'false',
    id: 'mock-user',
    username: 'demo',
    displayName: '演示账号',
    email: 'demo@example.com',
    instId: 'mock-inst',
    instName: 'BrainID',
    passwordSetType: 0,
    authorities: ['ROLE_USER']
  };
}

async function mockSession(page: Page, token: unknown) {
  await page.route('**/sign/login/session', (route) =>
    route.fulfill({ status: 200, contentType: 'application/json', body: envelope(token) })
  );
}

test.describe('OAuth device approval', () => {
  test.beforeAll(() => {
    if (!oauthBaseUrl) {
      throw new Error(
        'E2E_BASE_URL is not configured; start the mock API and the OAuth dev server, then set it (for example http://localhost:4200)'
      );
    }
  });

  test('approves a pending device code and reports the result', async ({ page }) => {
    await mockSession(page, mockToken());
    let submitted: unknown = null;
    await page.route('**/sign/device**', (route) => {
      if (route.request().method() === 'GET') {
        return route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({
            userCode: 'BCZDFGHJ',
            clientId: 'cli',
            clientName: 'Test CLI',
            status: 'PENDING',
            scopes: ['openid', 'profile']
          })
        });
      }
      submitted = route.request().postDataJSON();
      return route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({ authReqId: 'cli', status: 'APPROVED' })
      });
    });

    await page.goto(`${oauthBaseUrl}/device?user_code=bczd-fghj`);

    await expect(page.getByRole('heading', { name: 'Authorize this device' })).toBeVisible();
    await expect(page.getByText('Test CLI')).toBeVisible();
    await expect(page.getByText('openid')).toBeVisible();
    await expect(page.getByText('BCZD FGHJ')).toBeVisible();

    await page.getByRole('button', { name: 'Approve' }).click();

    await expect(page.getByRole('heading', { name: 'Device approved' })).toBeVisible();
    expect(submitted).toEqual({ userCode: 'BCZDFGHJ', approve: true });
  });

  test('sends signed-out visitors to sign in and returns to the device page', async ({ page }) => {
    await mockSession(page, null);

    await page.goto(`${oauthBaseUrl}/device?user_code=BCZDFGHJ`);

    await expect(page).toHaveURL((url) => {
      if (!url.pathname.endsWith('/login')) {
        return false;
      }
      const redirectUri = url.searchParams.get('redirect_uri') ?? '';
      return redirectUri.includes('/device?user_code=BCZDFGHJ');
    });
  });
});

test.describe('OAuth invitation acceptance', () => {
  test.beforeAll(() => {
    if (!oauthBaseUrl) {
      throw new Error(
        'E2E_BASE_URL is not configured; start the mock API and the OAuth dev server, then set it (for example http://localhost:4200)'
      );
    }
  });

  test('creates an account from a valid invitation', async ({ page }) => {
    let accepted: unknown = null;
    await page.route('**/sign/invitations/validate**', (route) =>
      route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          valid: true,
          email: 'invite@example.com',
          orgId: 'org-1',
          orgName: 'Example Org',
          expires: '2026-12-31T00:00:00Z'
        })
      })
    );
    await page.route('**/sign/invitations/accept', (route) => {
      accepted = route.request().postDataJSON();
      return route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          id: 'user-1',
          username: 'invite@example.com',
          email: 'invite@example.com',
          displayName: 'New User',
          orgId: 'org-1'
        })
      });
    });

    await page.goto(`${oauthBaseUrl}/invitation?token=valid-token`);

    await expect(page.getByRole('heading', { name: 'Accept your invitation' })).toBeVisible();
    await expect(page.getByText('Example Org')).toBeVisible();
    await expect(page.getByText('invite@example.com')).toBeVisible();

    await page.getByLabel('Display name').fill('New User');
    await page.getByLabel('Password', { exact: true }).fill('secret-pass');
    await page.getByLabel('Confirm password').fill('secret-pass');
    await page.getByRole('button', { name: 'Create account' }).click();

    await expect(page.getByRole('heading', { name: 'Your account is ready' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Go to sign in' })).toBeVisible();
    expect(accepted).toEqual({
      token: 'valid-token',
      password: 'secret-pass',
      displayName: 'New User'
    });
  });

  test('reports an unusable invitation link', async ({ page }) => {
    await page.route('**/sign/invitations/validate**', (route) =>
      route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({ valid: false })
      })
    );

    await page.goto(`${oauthBaseUrl}/invitation?token=expired-token`);

    await expect(page.getByRole('heading', { name: 'Invitation unavailable' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Back to sign in' })).toBeVisible();
  });
});
