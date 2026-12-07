import { expect, test, type Page } from '@playwright/test';

const oauthBaseUrl = process.env.E2E_BASE_URL ?? 'http://localhost:4200';
const ucBaseUrl = process.env.E2E_UC_BASE_URL ?? 'http://localhost:4202';

function envelope(data: unknown): string {
  return JSON.stringify({ code: 0, message: 'ok', data });
}

function mockToken(overrides: Record<string, unknown> = {}) {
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
    authorities: ['ROLE_USER'],
    ...overrides
  };
}

async function mockSession(page: Page, token: unknown) {
  await page.route('**/sign/login/session', (route) =>
    route.fulfill({ status: 200, contentType: 'application/json', body: envelope(token) })
  );
}

function isUserCenter(url: URL): boolean {
  return url.origin === new URL(ucBaseUrl).origin;
}

test.describe('OAuth QR sign-in', () => {
  test('polls the QR status and offers a refresh after expiry', async ({ page }) => {
    await page.route('**/sign/logon/qrcode', (route) =>
      route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: envelope({
          ticket: 'ticket',
          pollToken: 'poll-token',
          scanUrl: 'https://example.com/scan'
        })
      })
    );
    let polls = 0;
    await page.route('**/sign/logon/qrcode/status**', (route) => {
      polls += 1;
      return route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: envelope({ status: polls === 1 ? 'PENDING' : 'EXPIRED' })
      });
    });

    await page.goto(`${oauthBaseUrl}/login`);

    await expect(page.getByText('Waiting for scan…')).toBeVisible();
    await expect(page.getByText('The QR code has expired')).toBeVisible({ timeout: 10000 });
    await expect(page.getByRole('button', { name: 'Refresh QR code' })).toBeVisible();
    expect(polls).toBeGreaterThan(1);
  });
});

test.describe('OAuth passwordless sign-in', () => {
  test('sends an email sign-in link', async ({ page }) => {
    let payload: unknown = null;
    await page.route('**/sign/passwordless/magic-link', (route) => {
      payload = route.request().postDataJSON();
      return route.fulfill({ status: 200, contentType: 'application/json', body: envelope(null) });
    });

    await page.goto(`${oauthBaseUrl}/login`);
    await page.getByRole('button', { name: 'Email link' }).click();
    await page.getByLabel('Email or username').fill('demo@example.com');
    await page.getByRole('button', { name: 'Send sign-in link' }).click();

    await expect(
      page
        .getByText('If the account exists, a sign-in link has been sent to its linked email.')
        .first()
    ).toBeVisible();
    expect(payload).toEqual({ account: 'demo@example.com' });
  });

  test('verifies an email code and completes sign-in', async ({ page }) => {
    await page.route('**/sign/passwordless/email-otp/send', (route) =>
      route.fulfill({ status: 200, contentType: 'application/json', body: envelope(null) })
    );
    await page.route('**/sign/passwordless/email-otp/verify', (route) =>
      route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: envelope(mockToken())
      })
    );

    await page.goto(`${oauthBaseUrl}/login`);
    await page.getByRole('button', { name: 'Email code' }).click();
    await page.getByLabel('Email or username').fill('demo@example.com');
    await page.getByRole('button', { name: 'Send code' }).click();
    await page.getByLabel('Verification code').fill('123456');
    await page.getByRole('button', { name: 'Verify and sign in' }).click();

    await expect(page).toHaveURL(isUserCenter);
  });

  test('continuously scans frames and signs in after a match', async ({ page }) => {
    const attempts: Array<{ username: string; framesBase64: string[] }> = [];
    await page.route('**/sign/face/verify/stream', (route) => {
      attempts.push(route.request().postDataJSON());
      const matched = attempts.length >= 2;
      return route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          matched,
          score: matched ? 0.96 : 0.2,
          subject: 'demo',
          message: matched ? 'Matched' : 'No face matched',
          framesEvaluated: 3,
          token: matched ? mockToken() : null
        })
      });
    });
    await page.addInitScript(() => {
      const canvas = document.createElement('canvas');
      canvas.width = 320;
      canvas.height = 240;
      const context = canvas.getContext('2d');
      if (context) {
        context.fillStyle = '#1d4ed8';
        context.fillRect(0, 0, canvas.width, canvas.height);
      }
      const stream = canvas.captureStream(5);
      const getUserMedia = async () => stream;
      if (navigator.mediaDevices) {
        Object.defineProperty(navigator.mediaDevices, 'getUserMedia', {
          configurable: true,
          value: getUserMedia
        });
      } else {
        Object.defineProperty(navigator, 'mediaDevices', {
          configurable: true,
          value: { getUserMedia }
        });
      }
    });

    await page.goto(`${oauthBaseUrl}/login`);
    await page.getByRole('button', { name: 'Face sign-in' }).click();
    await page.getByLabel('Username').fill('demo');
    await page.getByRole('button', { name: 'Start face scan' }).click();
    await expect(page.getByText('Scanning your face…').first()).toBeVisible();

    await expect(page).toHaveURL(isUserCenter, { timeout: 15000 });
    expect(attempts.length).toBeGreaterThanOrEqual(2);
    expect(attempts[0]?.username).toBe('demo');
    expect(attempts[0]?.framesBase64.length).toBeGreaterThan(1);
  });
});

test.describe('OAuth trust and social handoff', () => {
  test('completes sign-in from a trust ticket', async ({ page }) => {
    await page.route('**/sign/login/trust**', (route) =>
      route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: envelope(mockToken())
      })
    );

    await page.goto(`${oauthBaseUrl}/login/trust?ticket=test-ticket`);

    await expect(page).toHaveURL(isUserCenter);
  });

  test('completes sign-in from a social callback', async ({ page }) => {
    await page.route('**/sign/logon/oauth20/callback/wecom**', (route) =>
      route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: envelope(mockToken())
      })
    );

    await page.goto(`${oauthBaseUrl}/passport/callback/wecom?code=mock-code&state=mock-state`);

    await expect(page).toHaveURL(isUserCenter);
  });
});

test.describe('OAuth locale and device decisions', () => {
  test('switches the interface language', async ({ page }) => {
    await page.goto(`${oauthBaseUrl}/login`);

    await page.getByRole('button', { name: 'English' }).click();

    await expect(page.getByRole('tab', { name: '账密' })).toBeVisible();
    await expect(page.getByRole('button', { name: '简体中文' })).toBeVisible();
  });

  test('denies a pending device code', async ({ page }) => {
    await mockSession(page, mockToken());
    let decision: unknown = null;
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
            scopes: ['openid']
          })
        });
      }
      decision = route.request().postDataJSON();
      return route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({ authReqId: 'cli', status: 'DENIED' })
      });
    });

    await page.goto(`${oauthBaseUrl}/device?user_code=bczd-fghj`);
    await page.getByRole('button', { name: 'Deny' }).click();

    await expect(page.getByRole('heading', { name: 'Device denied' })).toBeVisible();
    expect(decision).toEqual({ userCode: 'BCZDFGHJ', approve: false });
  });

  test('reports an expired device code', async ({ page }) => {
    await mockSession(page, mockToken());
    await page.route('**/sign/device**', (route) =>
      route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          userCode: 'BCZDFGHJ',
          clientId: 'cli',
          clientName: 'Test CLI',
          status: 'EXPIRED',
          scopes: []
        })
      })
    );

    await page.goto(`${oauthBaseUrl}/device?user_code=BCZDFGHJ`);

    await expect(page.getByRole('heading', { name: 'Device code expired' })).toBeVisible();
  });
});
