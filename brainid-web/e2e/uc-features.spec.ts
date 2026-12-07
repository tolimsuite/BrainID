import { expect, test, type Page } from '@playwright/test';

const ucBaseUrl = process.env.E2E_UC_BASE_URL ?? 'http://localhost:4202';
const oauthBaseUrl = process.env.E2E_BASE_URL ?? 'http://localhost:4200';

const oauthLogoutUrl = new URL('/logout', `${oauthBaseUrl}/`).toString();

function envelope(data: unknown): string {
  return JSON.stringify({ code: 0, message: 'ok', data });
}

function json(data: unknown) {
  return { status: 200, contentType: 'application/json', body: JSON.stringify(data) };
}

function sessionToken() {
  return {
    twoFactor: 0,
    ticket: 'mock-ticket',
    type: 'Bearer',
    token: 'mock-access-token',
    expired: 3600,
    id: 'mock-user',
    username: 'demo',
    displayName: 'demo',
    authorities: ['ROLE_USER']
  };
}

async function stubSession(page: Page) {
  await page.route('**/sign/auth/token/refresh', (route) =>
    route.fulfill({ status: 200, contentType: 'application/json', body: envelope(sessionToken()) })
  );
  await page.route('**/uc/csrf', (route) =>
    route.fulfill({ status: 200, contentType: 'application/json', body: '{}' })
  );
}

function pathIs(suffix: string) {
  return (url: URL) => url.pathname.endsWith(suffix);
}

function lastRequest(requests: URL[]): URL {
  return requests[requests.length - 1];
}

function pageRows<T>(rows: T[], page: number, size: number) {
  return rows.slice((page - 1) * size, page * size);
}

const profile = {
  username: 'demo',
  displayName: 'Demo User',
  nickName: 'demo',
  givenName: 'Demo',
  familyName: 'User',
  webSite: 'https://example.com',
  locale: 'en',
  timeZone: 'Asia/Shanghai',
  preferredLanguage: 'en',
  email: 'demo@example.com',
  emailVerified: true,
  mobile: '+86 138 0000 0000',
  mobileVerified: false
};

const tinyPng =
  'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==';

const mfaStatus = {
  totpEnabled: true,
  digits: 6,
  period: 30,
  issuer: 'BrainID',
  recoveryRemaining: 5
};

const overviewPasskeys = [
  {
    id: 'pk-1',
    credentialId: 'cred-1',
    displayName: 'MacBook Touch ID',
    deviceType: 'singleDevice'
  },
  { id: 'pk-2', credentialId: 'cred-2', displayName: 'YubiKey 5C', deviceType: 'crossPlatform' }
];

const overviewDevices = {
  page: 1,
  size: 5,
  total: 3,
  rows: [
    {
      id: 'device-1',
      deviceId: 'dev-1',
      name: 'Work laptop',
      platform: 'macOS',
      trustState: 'trusted',
      lastSeen: '2026-02-01T08:30:00Z',
      createdDate: '2026-01-01T09:00:00Z'
    },
    {
      id: 'device-2',
      deviceId: 'dev-2',
      name: 'Travel phone',
      platform: 'iOS',
      trustState: 'trusted',
      lastSeen: '2026-02-02T08:30:00Z',
      createdDate: '2026-01-02T09:00:00Z'
    }
  ]
};

const overviewTokens = {
  page: 0,
  size: 5,
  total: 4,
  items: [
    {
      id: 'token-1',
      name: 'Deploy token',
      tokenPrefix: 'bid',
      scopes: [],
      status: 'ACTIVE',
      expiresAt: '2026-06-30T12:00:00Z',
      lastUsed: '2026-02-01T08:30:00Z',
      createdDate: '2026-01-01T09:00:00Z'
    },
    {
      id: 'token-2',
      name: 'Backup token',
      tokenPrefix: 'bak',
      scopes: ['openid'],
      status: 'REVOKED',
      expiresAt: '2026-05-30T12:00:00Z',
      lastUsed: '2026-01-15T08:30:00Z',
      createdDate: '2026-01-01T09:00:00Z'
    }
  ]
};

async function stubOverview(page: Page) {
  await page.route(pathIs('/uc/profile'), (route) => route.fulfill(json(profile)));
  await page.route(pathIs('/uc/mfa'), (route) => route.fulfill(json(mfaStatus)));
  await page.route(pathIs('/uc/passkeys'), (route) => route.fulfill(json(overviewPasskeys)));
  await page.route(pathIs('/uc/devices'), (route) => route.fulfill(json(overviewDevices)));
  await page.route(pathIs('/uc/tokens'), (route) => route.fulfill(json(overviewTokens)));
}

test.describe('user center features', () => {
  test.use({ locale: 'en-US', colorScheme: 'light' });

  test.beforeEach(async ({ page }) => {
    await stubSession(page);
  });

  test('renders the overview with security counts and recent activity', async ({ page }) => {
    await stubOverview(page);

    await page.goto(`${ucBaseUrl}/`);

    await expect(page.getByRole('heading', { name: 'Overview' })).toBeVisible();
    await expect(page.getByText('Demo User')).toBeVisible();
    await expect(page.getByText('@demo')).toBeVisible();
    await expect(page.getByText('demo@example.com')).toBeVisible();

    await expect(page.getByRole('heading', { name: 'Security summary' })).toBeVisible();
    const definitions = page.getByRole('definition');
    await expect(definitions.nth(0)).toContainText('Enabled');
    await expect(definitions.nth(0)).toContainText('Recovery codes remaining: 5');
    await expect(definitions.nth(1)).toHaveText('2');
    await expect(definitions.nth(2)).toHaveText('3');
    await expect(definitions.nth(3)).toHaveText('4');

    await expect(page.getByRole('heading', { name: 'Recent devices' })).toBeVisible();
    await expect(page.getByText('Work laptop')).toBeVisible();
    await expect(page.getByText('Travel phone')).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Recent access tokens' })).toBeVisible();
    await expect(page.getByText('Deploy token')).toBeVisible();
    await expect(page.getByText('Backup token')).toBeVisible();

    await expect(page.getByRole('heading', { name: 'Quick actions' })).toBeVisible();
    await expect(page.getByRole('link', { name: 'Access tokens' }).last()).toHaveAttribute(
      'href',
      '/tokens'
    );
    await expect(page.getByRole('link', { name: 'Privacy' }).last()).toHaveAttribute(
      'href',
      '/privacy'
    );
    await expect(page).toHaveURL(`${ucBaseUrl}/`);
  });

  test('changes the email through the contact challenge flow', async ({ page }) => {
    const requests: { path: string; body: unknown }[] = [];
    await page.route(pathIs('/uc/profile'), (route) => route.fulfill(json(profile)));
    await page.route(pathIs('/uc/profile/email/change/confirm'), (route) => {
      requests.push({
        path: new URL(route.request().url()).pathname,
        body: route.request().postDataJSON()
      });
      return route.fulfill(
        json({ ...profile, email: 'new@example.com', emailVerified: true, mobileVerified: false })
      );
    });
    await page.route(pathIs('/uc/profile/email/change'), (route) => {
      requests.push({
        path: new URL(route.request().url()).pathname,
        body: route.request().postDataJSON()
      });
      return route.fulfill(json({ destination: 'new@example.com', resendIntervalSeconds: 30 }));
    });

    await page.goto(`${ucBaseUrl}/profile`);

    await expect(page.getByRole('heading', { name: 'Profile' })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Contact information' })).toBeVisible();
    await expect(page.getByText('demo@example.com')).toBeVisible();

    await page.getByRole('button', { name: 'Change email' }).click();
    const dialog = page.getByRole('dialog');
    await expect(dialog.getByRole('heading', { name: 'Change email' })).toBeVisible();

    await dialog.getByLabel('New email').fill('new@example.com');
    await dialog.getByLabel('Current password').fill('secret');
    await dialog.getByRole('button', { name: 'Send code' }).click();

    await expect.poll(() => requests.length).toBe(1);
    expect(requests[0].path).toBe('/apis/brainid.tolim.cn/v1alpha1/uc/profile/email/change');
    expect(requests[0].body).toEqual({ value: 'new@example.com', password: 'secret' });
    await expect(
      dialog.getByText('Verification code sent to new@example.com', { exact: true })
    ).toBeVisible();

    await dialog.getByLabel('Verification code').fill('123456');
    await dialog.getByRole('button', { name: 'Confirm change' }).click();

    await expect.poll(() => requests.length).toBe(2);
    expect(requests[1].path).toBe(
      '/apis/brainid.tolim.cn/v1alpha1/uc/profile/email/change/confirm'
    );
    expect(requests[1].body).toEqual({
      value: 'new@example.com',
      code: '123456',
      password: 'secret'
    });

    await expect(page.getByText('new@example.com')).toBeVisible();
    await expect(page.getByText('demo@example.com')).toHaveCount(0);
    await expect(page.getByText('Verified', { exact: true })).toHaveCount(1);
    await expect(page.getByRole('dialog')).toHaveCount(0);
  });

  test('changes the mobile number through the contact challenge flow', async ({ page }) => {
    const requests: { path: string; body: unknown }[] = [];
    await page.route(pathIs('/uc/profile'), (route) => route.fulfill(json(profile)));
    await page.route(pathIs('/uc/profile/mobile/change/confirm'), (route) => {
      requests.push({
        path: new URL(route.request().url()).pathname,
        body: route.request().postDataJSON()
      });
      return route.fulfill(
        json({
          ...profile,
          emailVerified: true,
          mobile: '+8613911112222',
          mobileVerified: true
        })
      );
    });
    await page.route(pathIs('/uc/profile/mobile/change'), (route) => {
      requests.push({
        path: new URL(route.request().url()).pathname,
        body: route.request().postDataJSON()
      });
      return route.fulfill(json({ destination: '+8613911112222', resendIntervalSeconds: 30 }));
    });

    await page.goto(`${ucBaseUrl}/profile`);

    await expect(page.getByRole('heading', { name: 'Contact information' })).toBeVisible();

    await page.getByRole('button', { name: 'Change mobile' }).click();
    const dialog = page.getByRole('dialog');
    await expect(dialog.getByRole('heading', { name: 'Change mobile' })).toBeVisible();

    await dialog.getByLabel('New mobile number').fill('+8613911112222');
    await dialog.getByLabel('Current password').fill('secret');
    await dialog.getByRole('button', { name: 'Send code' }).click();

    await expect.poll(() => requests.length).toBe(1);
    expect(requests[0].body).toEqual({ value: '+8613911112222', password: 'secret' });

    await dialog.getByLabel('Verification code').fill('654321');
    await dialog.getByRole('button', { name: 'Confirm change' }).click();

    await expect.poll(() => requests.length).toBe(2);
    expect(requests[1].path).toBe(
      '/apis/brainid.tolim.cn/v1alpha1/uc/profile/mobile/change/confirm'
    );
    expect(requests[1].body).toEqual({
      value: '+8613911112222',
      code: '654321',
      password: 'secret'
    });

    await expect(page.getByText('+8613911112222')).toBeVisible();
    await expect(page.getByText('+86 138 0000 0000')).toHaveCount(0);
    await expect(page.getByRole('dialog')).toHaveCount(0);
  });

  test('removes the profile avatar after confirmation', async ({ page }) => {
    let deletedPath = '';
    let deletedMethod = '';
    await page.route(pathIs('/uc/profile/avatar'), (route) => {
      deletedMethod = route.request().method();
      deletedPath = new URL(route.request().url()).pathname;
      return route.fulfill({ status: 204 });
    });
    await page.route(pathIs('/uc/profile'), (route) =>
      route.fulfill(json({ ...profile, picture: tinyPng }))
    );

    await page.goto(`${ucBaseUrl}/profile`);

    await expect(page.getByRole('heading', { name: 'Profile' })).toBeVisible();
    await expect(page.getByRole('img', { name: 'Avatar' })).toBeVisible();

    await page.getByRole('button', { name: 'Remove avatar' }).click();
    const confirm = page.getByRole('alertdialog');
    await expect(confirm.getByRole('heading', { name: 'Remove avatar' })).toBeVisible();
    await confirm.getByRole('button', { name: 'Remove avatar', exact: true }).click();

    await expect.poll(() => deletedPath).toBe('/apis/brainid.tolim.cn/v1alpha1/uc/profile/avatar');
    expect(deletedMethod).toBe('DELETE');
    await expect(page.getByRole('img', { name: 'Avatar' })).toHaveCount(0);
    await expect(page.getByText('D', { exact: true })).toBeVisible();
  });

  test('filters personal access tokens and resets pagination', async ({ page }) => {
    const requests: URL[] = [];
    const firstPage = Array.from({ length: 50 }, (_, index) => ({
      id: `token-${index + 1}`,
      name: index === 0 ? 'Deploy token' : `CI token ${index + 1}`,
      tokenPrefix: 'bid',
      scopes: [],
      status: 'ACTIVE',
      expiresAt: '2026-06-30T12:00:00Z',
      lastUsed: '2026-02-01T08:30:00Z',
      createdDate: '2026-01-01T09:00:00Z'
    }));
    const secondPage = [
      {
        id: 'token-51',
        name: 'Final token',
        tokenPrefix: 'bid',
        scopes: ['openid'],
        status: 'REVOKED',
        expiresAt: '2026-06-30T12:00:00Z',
        lastUsed: '2026-02-01T08:30:00Z',
        createdDate: '2026-01-01T09:00:00Z'
      }
    ];
    await page.route(pathIs('/uc/tokens'), (route) => {
      if (route.request().method() !== 'GET') {
        return route.fallback();
      }
      const url = new URL(route.request().url());
      requests.push(url);
      const requested = Number(url.searchParams.get('page') ?? '0');
      return route.fulfill(
        json({
          items: requested === 0 ? firstPage : secondPage,
          page: requested,
          size: 50,
          total: 51
        })
      );
    });

    await page.goto(`${ucBaseUrl}/tokens`);

    await expect(page.getByRole('heading', { name: 'Personal access tokens' })).toBeVisible();
    await expect(page.getByText('Page 1 of 2')).toBeVisible();

    await page.getByRole('button', { name: 'Next' }).click();
    await expect(page.getByText('Final token')).toBeVisible();
    await expect(page.getByText('Page 2 of 2')).toBeVisible();
    await expect.poll(() => lastRequest(requests).searchParams.get('page')).toBe('1');

    await page.getByRole('searchbox', { name: 'Search' }).fill('deploy');
    await expect.poll(() => lastRequest(requests).searchParams.get('q')).toBe('deploy');
    await expect(page.getByText('Page 1 of 2')).toBeVisible();
    expect(lastRequest(requests).searchParams.get('page')).toBe('0');

    await page.getByRole('combobox', { name: 'Status' }).click();
    await page.getByRole('option', { name: 'Revoked' }).click();
    await expect.poll(() => lastRequest(requests).searchParams.get('status')).toBe('REVOKED');

    const filtered = lastRequest(requests);
    expect(filtered.searchParams.get('page')).toBe('0');
    expect(filtered.searchParams.get('q')).toBe('deploy');
    expect(filtered.searchParams.get('status')).toBe('REVOKED');

    await page.getByRole('button', { name: 'Clear filters' }).click();
    await expect.poll(() => lastRequest(requests).searchParams.has('q')).toBe(false);
    await expect.poll(() => lastRequest(requests).searchParams.has('status')).toBe(false);
    expect(lastRequest(requests).searchParams.get('page')).toBe('0');
    await expect(page.getByRole('searchbox', { name: 'Search' })).toHaveValue('');
  });

  test('filters trusted devices with search, state and pagination', async ({ page }) => {
    const requests: URL[] = [];
    const devices = Array.from({ length: 11 }, (_, index) => ({
      id: `device-${index + 1}`,
      deviceId: `dev-${index + 1}`,
      name: `Device ${index + 1}`,
      platform: 'macOS',
      trustState: 'trusted',
      lastSeen: '2026-02-01T08:30:00Z',
      createdDate: '2026-01-01T09:00:00Z'
    }));
    await page.route(pathIs('/uc/devices'), (route) => {
      if (route.request().method() !== 'GET') {
        return route.fallback();
      }
      const url = new URL(route.request().url());
      requests.push(url);
      const requested = Number(url.searchParams.get('page') ?? '1');
      return route.fulfill(
        json({
          page: requested,
          size: 10,
          total: devices.length,
          rows: pageRows(devices, requested, 10)
        })
      );
    });

    await page.goto(`${ucBaseUrl}/devices`);

    await expect(page.getByRole('heading', { name: 'Trusted devices' })).toBeVisible();
    await expect(page.getByText('Showing 10 of 11 devices')).toBeVisible();
    await expect(page.getByText('Page 1 of 2')).toBeVisible();

    await page.getByRole('button', { name: 'Next' }).click();
    await expect(page.getByText('Page 2 of 2')).toBeVisible();
    await expect(page.getByText('Device 11')).toBeVisible();
    expect(lastRequest(requests).searchParams.get('page')).toBe('2');

    await page.getByRole('searchbox', { name: 'Search' }).fill('laptop');
    await expect.poll(() => lastRequest(requests).searchParams.get('q')).toBe('laptop');
    expect(lastRequest(requests).searchParams.get('page')).toBe('1');

    await page.getByRole('combobox', { name: 'Trust state' }).click();
    await page.getByRole('option', { name: 'Trusted', exact: true }).click();
    await expect.poll(() => lastRequest(requests).searchParams.get('state')).toBe('TRUSTED');

    const filtered = lastRequest(requests);
    expect(filtered.searchParams.get('q')).toBe('laptop');
    expect(filtered.searchParams.get('state')).toBe('TRUSTED');
    expect(filtered.searchParams.get('page')).toBe('1');
    await expect(page.getByText('Showing 10 of 11 devices')).toBeVisible();
  });

  test('revokes all devices and redirects to oauth logout', async ({ page }) => {
    let revokeAllMethod = '';
    let revokeAllPath = '';
    await page.route(pathIs('/uc/devices/revoke-all'), (route) => {
      revokeAllMethod = route.request().method();
      revokeAllPath = new URL(route.request().url()).pathname;
      return route.fulfill(json({ revoked: 1 }));
    });
    await page.route(pathIs('/uc/devices'), (route) =>
      route.fulfill(
        json({
          page: 1,
          size: 10,
          total: 1,
          rows: [
            {
              id: 'device-1',
              deviceId: 'dev-1',
              name: 'Work laptop',
              platform: 'macOS',
              trustState: 'trusted',
              lastSeen: '2026-02-01T08:30:00Z',
              createdDate: '2026-01-01T09:00:00Z'
            }
          ]
        })
      )
    );
    await page.route(/\/logout$/, (route) =>
      route.fulfill({
        status: 200,
        contentType: 'text/html',
        body: '<!doctype html><html lang="en"><body>Signed out</body></html>'
      })
    );

    await page.goto(`${ucBaseUrl}/devices`);

    await expect(page.getByRole('heading', { name: 'Trusted devices' })).toBeVisible();
    await page.getByRole('button', { name: 'Sign out all devices' }).click();

    const confirm = page.getByRole('alertdialog');
    await expect(confirm.getByRole('heading', { name: 'Sign out all devices?' })).toBeVisible();
    await confirm.getByRole('button', { name: 'Sign out all devices', exact: true }).click();

    await expect
      .poll(() => revokeAllPath)
      .toBe('/apis/brainid.tolim.cn/v1alpha1/uc/devices/revoke-all');
    expect(revokeAllMethod).toBe('POST');
    await expect(page).toHaveURL((url) => url.href === oauthLogoutUrl || url.pathname === '/login');
    expect(new URL(page.url()).search).toBe('');
  });

  test('filters privacy requests by type and status', async ({ page }) => {
    const requests: URL[] = [];
    await page.route(pathIs('/uc/privacy/requests'), (route) => {
      const url = new URL(route.request().url());
      requests.push(url);
      return route.fulfill(
        json({
          page: 1,
          size: 20,
          total: 1,
          rows: [
            {
              id: 'request-1',
              type: 'DELETE',
              status: 'COMPLETED',
              requestedDate: '2026-01-10T10:00:00Z',
              completedDate: '2026-01-11T10:00:00Z'
            }
          ]
        })
      );
    });

    await page.goto(`${ucBaseUrl}/privacy`);

    await expect(page.getByRole('heading', { name: 'Privacy and data' })).toBeVisible();
    await expect(page.getByRole('table', { name: 'Request history' })).toBeVisible();

    await page.getByRole('combobox', { name: 'Request type' }).click();
    await page.getByRole('option', { name: 'Deletion' }).click();
    await expect.poll(() => lastRequest(requests).searchParams.get('type')).toBe('DELETE');

    await page.getByRole('combobox', { name: 'Status' }).click();
    await page.getByRole('option', { name: 'Completed' }).click();
    await expect.poll(() => lastRequest(requests).searchParams.get('status')).toBe('COMPLETED');

    const filtered = lastRequest(requests);
    expect(filtered.searchParams.get('type')).toBe('DELETE');
    expect(filtered.searchParams.get('status')).toBe('COMPLETED');
    expect(filtered.searchParams.get('page')).toBe('1');

    await page.getByRole('button', { name: 'Clear filters' }).click();
    await expect.poll(() => lastRequest(requests).searchParams.has('type')).toBe(false);
    await expect.poll(() => lastRequest(requests).searchParams.has('status')).toBe(false);
  });

  test('generates and revokes mfa recovery codes', async ({ page }) => {
    const codes = Array.from({ length: 10 }, (_, index) => `BID-${index + 1}0-CODE`);
    const requests: string[] = [];
    await page.route(pathIs('/uc/mfa'), (route) => {
      if (route.request().method() !== 'GET') {
        return route.fallback();
      }
      return route.fulfill(json({ totpEnabled: true, digits: 6, period: 30, issuer: 'BrainID' }));
    });
    await page.route(pathIs('/uc/mfa/recovery-codes'), (route) => {
      const method = route.request().method();
      requests.push(method);
      if (method === 'POST') {
        return route.fulfill(json({ codes }));
      }
      if (method === 'DELETE') {
        return route.fulfill(json(null));
      }
      return route.fulfill(json({ remaining: 2 }));
    });

    await page.goto(`${ucBaseUrl}/mfa`);

    await expect(page.getByRole('heading', { name: 'Two-factor authentication' })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Recovery codes' })).toBeVisible();
    await expect(page.getByText('2 recovery codes remaining')).toBeVisible();
    expect(requests[0]).toBe('GET');

    await page.getByRole('button', { name: 'Generate recovery codes' }).click();

    const dialog = page.getByRole('dialog');
    await expect(dialog.getByRole('heading', { name: 'Save your recovery codes' })).toBeVisible();
    const codeList = dialog.getByRole('list', { name: 'Recovery codes' });
    await expect(codeList.getByText(codes[0], { exact: true })).toBeVisible();
    await expect(codeList.getByText(codes[9], { exact: true })).toBeVisible();
    await expect(dialog.getByRole('button', { name: 'Copy codes' })).toBeVisible();
    await expect(dialog.getByRole('button', { name: 'Download codes' })).toBeVisible();
    await expect.poll(() => requests.includes('POST')).toBe(true);

    await dialog.getByRole('button', { name: 'Close' }).click();
    await expect(page.getByRole('dialog')).toHaveCount(0);
    await expect(page.getByText('10 recovery codes remaining')).toBeVisible();

    await page.getByRole('button', { name: 'Revoke recovery codes' }).click();
    const confirm = page.getByRole('alertdialog');
    await expect(confirm.getByRole('heading', { name: 'Revoke recovery codes' })).toBeVisible();
    await confirm.getByRole('button', { name: 'Revoke recovery codes', exact: true }).click();

    await expect.poll(() => requests.includes('DELETE')).toBe(true);
    await expect(page.getByText('No recovery codes generated')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Generate recovery codes' })).toBeVisible();
  });

  test('switches locale on the overview and keeps quick links translated', async ({ page }) => {
    await stubOverview(page);

    await page.goto(`${ucBaseUrl}/`);

    await expect(page.getByRole('heading', { name: 'Overview' })).toBeVisible();
    await expect(page.locator('html')).toHaveAttribute('lang', 'en');

    await page.getByRole('button', { name: 'Switch language' }).click();

    await expect(page.getByRole('heading', { name: '概览' })).toBeVisible();
    await expect(page.locator('html')).toHaveAttribute('lang', 'zh-CN');
    await expect(page.getByRole('heading', { name: '快捷操作' })).toBeVisible();
    await expect(page.getByRole('link', { name: '访问令牌' }).last()).toHaveAttribute(
      'href',
      '/tokens'
    );
  });
});
