import { expect, test, type Page } from '@playwright/test';

const ucBaseUrl = process.env.E2E_UC_BASE_URL ?? 'http://localhost:4202';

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
  mobile: '+86 138 0000 0000'
};

test.describe('user center flows', () => {
  test.use({ locale: 'en-US', colorScheme: 'light' });

  test.beforeEach(async ({ page }) => {
    await stubSession(page);
  });

  test('paginates personal access tokens', async ({ page }) => {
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
        status: 'ACTIVE',
        expiresAt: '2026-06-30T12:00:00Z',
        lastUsed: '2026-02-01T08:30:00Z',
        createdDate: '2026-01-01T09:00:00Z'
      }
    ];
    const requestedPages: number[] = [];
    await page.route(pathIs('/uc/tokens'), (route) => {
      if (route.request().method() !== 'GET') {
        return route.fallback();
      }
      const requested = Number(new URL(route.request().url()).searchParams.get('page') ?? '0');
      requestedPages.push(requested);
      return route.fulfill(
        json({
          items: requested === 0 ? firstPage : secondPage,
          page: requested + 1,
          size: 50,
          total: 51
        })
      );
    });

    await page.goto(`${ucBaseUrl}/tokens`);

    await expect(page.getByRole('heading', { name: 'Personal access tokens' })).toBeVisible();
    await expect(page.getByText('Deploy token')).toBeVisible();
    await expect(page.getByText('Page 1 of 2')).toBeVisible();

    await page.getByRole('button', { name: 'Next' }).click();

    await expect(page.getByText('Final token')).toBeVisible();
    await expect(page.getByText('Page 2 of 2')).toBeVisible();
    await expect(page.getByText('Deploy token')).toHaveCount(0);
    await expect.poll(() => requestedPages.includes(1)).toBe(true);
    expect(requestedPages[0]).toBe(0);
    expect(requestedPages[requestedPages.length - 1]).toBe(1);
  });

  test('paginates trusted devices and revokes the last row', async ({ page }) => {
    const firstPage = Array.from({ length: 10 }, (_, index) => ({
      id: `device-${index + 1}`,
      deviceId: `dev-${index + 1}`,
      name: index === 0 ? 'Work laptop' : `Laptop ${index + 1}`,
      platform: 'macOS',
      trustState: 'trusted',
      lastSeen: '2026-02-01T08:30:00Z',
      createdDate: '2026-01-01T09:00:00Z'
    }));
    const secondPage = [
      {
        id: 'device-11',
        deviceId: 'dev-11',
        name: 'Travel phone',
        platform: 'iOS',
        trustState: 'trusted',
        lastSeen: '2026-02-02T08:30:00Z',
        createdDate: '2026-01-02T09:00:00Z'
      }
    ];
    const revoked = new Set<string>();
    const requestedPages: number[] = [];
    let revokePath = '';
    await page.route(pathIs('/uc/devices'), (route) => {
      if (route.request().method() !== 'GET') {
        return route.fallback();
      }
      const requested = Number(new URL(route.request().url()).searchParams.get('page') ?? '1');
      requestedPages.push(requested);
      const pageTwoRows = secondPage.filter((device) => !revoked.has(device.id));
      return route.fulfill(
        json({
          page: requested,
          size: 10,
          total: 11 - revoked.size,
          rows: requested === 2 ? pageTwoRows : firstPage
        })
      );
    });
    await page.route(
      (url) => /\/uc\/devices\/[^/]+\/revoke$/.test(url.pathname),
      (route) => {
        revokePath = new URL(route.request().url()).pathname;
        revoked.add('device-11');
        return route.fulfill(json(null));
      }
    );

    await page.goto(`${ucBaseUrl}/devices`);

    await expect(page.getByRole('heading', { name: 'Trusted devices' })).toBeVisible();
    await expect(page.getByText('Showing 10 of 11 devices')).toBeVisible();

    await page.getByRole('button', { name: 'Next' }).click();

    await expect(page.getByText('Travel phone')).toBeVisible();
    await expect(page.getByText('Showing 1 of 11 devices')).toBeVisible();
    await expect(page.getByText('Page 2 of 2')).toBeVisible();

    await page.getByRole('button', { name: 'Revoke Travel phone' }).click();
    await expect(page.getByRole('alertdialog')).toBeVisible();
    await page
      .getByRole('alertdialog')
      .getByRole('button', { name: 'Revoke', exact: true })
      .click();

    await expect
      .poll(() => revokePath)
      .toBe('/apis/brainid.tolim.cn/v1alpha1/uc/devices/device-11/revoke');
    await expect.poll(() => requestedPages[requestedPages.length - 1]).toBe(1);
    await expect(page.getByText('Travel phone')).toHaveCount(0);
    await expect(page.getByText('Work laptop')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Next' })).toHaveCount(0);
  });

  test('lists privacy requests, paginates and exports data', async ({ page }) => {
    const firstPage = Array.from({ length: 20 }, (_, index) => ({
      id: `request-${index + 1}`,
      type: 'EXPORT',
      status: index % 2 === 0 ? 'COMPLETED' : 'PENDING',
      requestedDate: '2026-01-10T10:00:00Z',
      completedDate: index % 2 === 0 ? '2026-01-11T10:00:00Z' : undefined
    }));
    const secondPage = Array.from({ length: 5 }, (_, index) => ({
      id: `request-${21 + index}`,
      type: 'DELETE',
      status: 'PENDING',
      requestedDate: '2026-02-01T10:00:00Z'
    }));
    const createdRequests: unknown[] = [];
    await page.route(pathIs('/uc/privacy/requests'), (route) => {
      if (route.request().method() === 'POST') {
        createdRequests.push(route.request().postDataJSON());
        return route.fulfill(json(null));
      }
      const requested = Number(new URL(route.request().url()).searchParams.get('page') ?? '1');
      return route.fulfill(
        json({
          page: requested,
          size: 20,
          total: 25,
          rows: requested === 1 ? firstPage : secondPage
        })
      );
    });
    await page.route(pathIs('/uc/privacy/export'), (route) =>
      route.fulfill(json({ generatedAt: '2026-02-01T10:00:00Z', profile: { username: 'demo' } }))
    );

    await page.goto(`${ucBaseUrl}/privacy`);

    await expect(page.getByRole('heading', { name: 'Privacy and data' })).toBeVisible();
    const table = page.getByRole('table', { name: 'Request history' });
    await expect(table.getByRole('row')).toHaveCount(21);
    await expect(page.getByText('Page 1 of 2')).toBeVisible();

    await page.getByRole('button', { name: 'Next' }).click();

    await expect(page.getByText('Page 2 of 2')).toBeVisible();
    await expect(table.getByRole('row')).toHaveCount(6);
    await expect(table.getByText('Deletion').first()).toBeVisible();

    const downloadPromise = page.waitForEvent('download');
    await page.getByRole('button', { name: 'Download my data' }).click();
    const download = await downloadPromise;
    expect(download.suggestedFilename()).toMatch(
      /^brainid-privacy-export-\d{4}-\d{2}-\d{2}\.json$/
    );

    await page.getByRole('button', { name: 'Request export' }).click();
    await expect.poll(() => createdRequests.length).toBe(1);
    expect(createdRequests[0]).toEqual({ type: 'EXPORT', confirm: false });

    await page.getByRole('button', { name: 'Request deletion' }).click();
    await page
      .getByRole('alertdialog')
      .getByRole('button', { name: 'Request deletion', exact: true })
      .click();
    await expect.poll(() => createdRequests.length).toBe(2);
    expect(createdRequests[1]).toEqual({ type: 'DELETE', confirm: true });
  });

  test('validates and submits the password change form', async ({ page }) => {
    let submitted: unknown = null;
    let passwordPosts = 0;
    await page.route(pathIs('/uc/password'), (route) => {
      passwordPosts += 1;
      submitted = route.request().postDataJSON();
      return route.fulfill(json(null));
    });

    await page.goto(`${ucBaseUrl}/password`);

    await expect(page.getByRole('heading', { name: 'Change password' })).toBeVisible();

    await page.getByLabel('Current password').fill('current-secret');
    await page.getByLabel('New password', { exact: true }).fill('next-secret-1');
    await page.getByLabel('Confirm password').fill('next-secret-2');
    await page.getByRole('button', { name: 'Change password' }).click();

    await expect(
      page.getByRole('alert').filter({ hasText: 'The passwords do not match' }).first()
    ).toBeVisible();
    expect(passwordPosts).toBe(0);

    await page.getByLabel('Confirm password').fill('next-secret-1');
    await page.getByRole('button', { name: 'Change password' }).click();

    await expect.poll(() => passwordPosts).toBe(1);
    expect(submitted).toEqual({
      oldPassword: 'current-secret',
      newPassword: 'next-secret-1',
      confirmPassword: 'next-secret-1'
    });
    await expect(page.getByText('Password changed').first()).toBeVisible();
  });

  test('sets up TOTP two-factor authentication', async ({ page }) => {
    const secret = 'JBSWY3DPEHPK3PXP';
    let enabled = false;
    let bindBody: unknown = null;
    await page.route(pathIs('/uc/mfa'), (route) =>
      route.fulfill(json({ totpEnabled: enabled, digits: 6, period: 30, issuer: 'BrainID' }))
    );
    await page.route(pathIs('/uc/mfa/totp/generate'), (route) =>
      route.fulfill(
        json({
          secret,
          otpauthUri: `otpauth://totp/BrainID:demo?secret=${secret}&issuer=BrainID`
        })
      )
    );
    await page.route(pathIs('/uc/mfa/totp/bind'), (route) => {
      bindBody = route.request().postDataJSON();
      enabled = true;
      return route.fulfill(json(null));
    });

    await page.goto(`${ucBaseUrl}/mfa`);

    await expect(page.getByRole('heading', { name: 'Two-factor authentication' })).toBeVisible();
    await expect(page.getByText('Not configured').first()).toBeVisible();

    await page.getByRole('button', { name: 'Set up authenticator' }).click();

    await expect(page.getByText(secret)).toBeVisible();
    await expect(page.getByRole('img', { name: 'Authenticator app QR code' })).toBeVisible();

    await page.locator('#mfa-code').fill('123456');
    await page.locator('#mfa-password').fill('account-secret');
    await page.getByRole('button', { name: 'Verify and enable' }).click();

    await expect
      .poll(() => bindBody)
      .toEqual({
        secret,
        code: '123456',
        password: 'account-secret'
      });
    await expect(page.getByText('Enabled', { exact: true })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Disable' })).toBeVisible();
  });

  test('lists passkeys and renames or removes them', async ({ page }) => {
    let passkeys = [
      {
        id: 'pk-1',
        credentialId: 'cred-1',
        displayName: 'MacBook Touch ID',
        deviceType: 'singleDevice',
        lastUsedDate: '2026-02-01T08:30:00Z'
      },
      {
        id: 'pk-2',
        credentialId: 'cred-2',
        displayName: 'YubiKey 5C',
        deviceType: 'crossPlatform'
      }
    ];
    let renameBody: unknown = null;
    let deletedPath = '';
    await page.route(pathIs('/uc/passkeys'), (route) => route.fulfill(json(passkeys)));
    await page.route(
      (url) => /\/uc\/passkeys\/[^/]+$/.test(url.pathname),
      (route) => {
        if (route.request().method() === 'PATCH') {
          renameBody = route.request().postDataJSON();
          passkeys = passkeys.map((passkey) =>
            passkey.credentialId === 'cred-1' ? { ...passkey, displayName: 'Work laptop' } : passkey
          );
          return route.fulfill(json(passkeys[0]));
        }
        deletedPath = new URL(route.request().url()).pathname;
        passkeys = passkeys.filter((passkey) => passkey.credentialId !== 'cred-2');
        return route.fulfill(json(null));
      }
    );

    await page.goto(`${ucBaseUrl}/passkey`);

    await expect(page.getByRole('heading', { name: 'Passkeys' })).toBeVisible();
    await expect(page.getByText('MacBook Touch ID')).toBeVisible();
    await expect(page.getByText('YubiKey 5C')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Rename' })).toHaveCount(2);
    await expect(page.getByRole('button', { name: 'Remove' })).toHaveCount(2);

    await page.getByRole('button', { name: 'Rename' }).first().click();
    const dialog = page.getByRole('dialog');
    await expect(dialog.getByRole('heading', { name: 'Rename' })).toBeVisible();
    await dialog.getByRole('textbox').fill('Work laptop');
    await dialog.getByRole('button', { name: 'Save' }).click();

    await expect.poll(() => renameBody).toEqual({ displayName: 'Work laptop' });
    await expect(page.getByText('Work laptop')).toBeVisible();

    await page
      .getByRole('listitem')
      .filter({ hasText: 'YubiKey 5C' })
      .getByRole('button', { name: 'Remove' })
      .click();
    await page
      .getByRole('alertdialog')
      .getByRole('button', { name: 'Remove', exact: true })
      .click();

    await expect.poll(() => deletedPath).toBe('/apis/brainid.tolim.cn/v1alpha1/uc/passkeys/cred-2');
    await expect(page.getByText('YubiKey 5C')).toHaveCount(0);
  });

  test('saves, updates and clears the application password', async ({ page }) => {
    let status: { configured: boolean; protectedApps: string[] } = {
      configured: false,
      protectedApps: ['legacy-app']
    };
    let setBody: unknown = null;
    let protectedBody: unknown = null;
    let clearMethod = '';
    await page.route(pathIs('/uc/app-password'), (route) => {
      const method = route.request().method();
      if (method === 'GET') {
        return route.fulfill(json(status));
      }
      if (method === 'DELETE') {
        clearMethod = method;
        status = { configured: false, protectedApps: status.protectedApps };
        return route.fulfill(json(status));
      }
      setBody = route.request().postDataJSON();
      status = { configured: true, protectedApps: status.protectedApps };
      return route.fulfill(json(status));
    });
    await page.route(pathIs('/uc/app-password/protected-apps'), (route) => {
      protectedBody = route.request().postDataJSON();
      const body = protectedBody as { appIds: string[] };
      status = { configured: status.configured, protectedApps: body.appIds };
      return route.fulfill(json(status));
    });

    await page.goto(`${ucBaseUrl}/app-password`);

    await expect(page.getByRole('heading', { name: 'Application password' })).toBeVisible();
    await expect(page.getByText('Not configured', { exact: true })).toBeVisible();
    await expect(page.locator('#app-password-protected')).toHaveValue('legacy-app');

    await page.locator('#app-password-old').fill('account-secret');
    await page.locator('#app-password-new').fill('app-secret-1');
    await page.locator('#app-password-confirm').fill('app-secret-1');
    await page.getByRole('button', { name: 'Save application password' }).click();

    await expect
      .poll(() => setBody)
      .toEqual({
        oldPassword: 'account-secret',
        newPassword: 'app-secret-1',
        confirmPassword: 'app-secret-1'
      });
    await expect(page.getByText('Configured', { exact: true })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Clear application password' })).toBeVisible();

    await page.locator('#app-password-protected').fill('legacy-app\nreporting');
    await page.getByRole('button', { name: 'Save', exact: true }).click();

    await expect.poll(() => protectedBody).toEqual({ appIds: ['legacy-app', 'reporting'] });

    await page.getByRole('button', { name: 'Clear application password' }).click();
    await page
      .getByRole('alertdialog')
      .getByRole('button', { name: 'Clear application password', exact: true })
      .click();

    await expect.poll(() => clearMethod).toBe('DELETE');
    await expect(page.getByText('Not configured', { exact: true })).toBeVisible();
  });

  test('starts and completes identity verification', async ({ page }) => {
    let startCalls = 0;
    let completeBody: unknown = null;
    await page.route(pathIs('/uc/identity/verification/status'), (route) =>
      route.fulfill({ status: 404, contentType: 'application/json', body: '{}' })
    );
    await page.route(pathIs('/uc/identity/verification/start'), (route) => {
      startCalls += 1;
      return route.fulfill(
        json({
          id: 'idv-1',
          type: 'IDV',
          provider: 'mock-provider',
          status: 'pending',
          reference: 'ref-42',
          createdDate: '2026-01-01T00:00:00Z'
        })
      );
    });
    await page.route(pathIs('/uc/identity/verification/complete'), (route) => {
      completeBody = route.request().postDataJSON();
      return route.fulfill(
        json({
          id: 'idv-1',
          type: 'IDV',
          provider: 'mock-provider',
          status: 'verified',
          score: 0.98,
          reference: 'ref-42',
          createdDate: '2026-01-01T00:00:00Z'
        })
      );
    });

    await page.goto(`${ucBaseUrl}/identity`);

    await expect(page.getByRole('heading', { name: 'Identity verification' })).toBeVisible();
    await expect(page.getByText('No identity verification yet')).toBeVisible();

    await page.getByRole('button', { name: 'Start verification' }).click();

    await expect.poll(() => startCalls).toBe(1);
    await expect(page.getByText('Pending', { exact: true })).toBeVisible();
    await expect(page.getByText('ref-42')).toBeVisible();

    await page.getByRole('button', { name: 'Complete verification' }).click();

    await expect.poll(() => completeBody).toEqual({ reference: 'ref-42' });
    await expect(page.getByText('Verified', { exact: true })).toBeVisible();
    await expect(page.getByText('Score: 0.98')).toBeVisible();
  });

  test('auto-approves an oauth authorization request', async ({ page }) => {
    const approvalBodies: unknown[] = [];
    await page.route(pathIs('/uc/oauth/approval/auto-token'), (route) => {
      if (route.request().method() === 'GET') {
        return route.fulfill(
          json({
            clientId: 'demo-app',
            appName: 'Demo App',
            scopes: ['openid', 'profile'],
            approvalPrompt: 'auto'
          })
        );
      }
      approvalBodies.push(route.request().postDataJSON());
      return route.fulfill(json('about:blank'));
    });

    await page.goto(`${ucBaseUrl}/oauth2/approve?oauth_approval=auto-token`);

    await expect.poll(() => approvalBodies.length).toBeGreaterThan(0);
    expect(approvalBodies[0]).toEqual({ approved: true, scopes: ['openid', 'profile'] });
    await expect(page).toHaveURL('about:blank');
  });

  test('submits a reduced scope set for manual oauth approval', async ({ page }) => {
    let approvalBody: unknown = null;
    await page.route(pathIs('/uc/oauth/approval/manual-token'), (route) => {
      if (route.request().method() === 'GET') {
        return route.fulfill(
          json({
            clientId: 'demo-app',
            appName: 'Demo App',
            scopes: ['openid', 'profile'],
            approvalPrompt: 'force'
          })
        );
      }
      approvalBody = route.request().postDataJSON();
      return route.fulfill(json('about:blank'));
    });

    await page.goto(`${ucBaseUrl}/oauth2/approve?oauth_approval=manual-token`);

    await expect(page.getByRole('heading', { name: 'Authorize application' })).toBeVisible();
    await expect(page.getByText('Demo App')).toBeVisible();
    await expect(page.getByText('profile', { exact: true })).toBeVisible();

    await page.locator('#scope-profile').click();
    await page.getByRole('button', { name: 'Approve' }).click();

    await expect.poll(() => approvalBody).toEqual({ approved: true, scopes: ['openid'] });
    await expect(page).toHaveURL('about:blank');
  });

  test('switches locale and theme', async ({ page }) => {
    await page.route(pathIs('/uc/profile'), (route) => route.fulfill(json(profile)));

    await page.goto(`${ucBaseUrl}/profile`);

    await expect(page.getByRole('heading', { name: 'Profile' })).toBeVisible();
    await expect(page.locator('html')).toHaveAttribute('lang', 'en');

    await page.getByRole('button', { name: 'Switch language' }).click();

    await expect(page.getByRole('heading', { name: '个人资料' })).toBeVisible();
    await expect(page.locator('html')).toHaveAttribute('lang', 'zh-CN');

    await page.getByRole('button', { name: '切换到深色主题' }).click();

    await expect(page.locator('html')).toHaveClass(/dark/);
  });

  test('renders the error page', async ({ page }) => {
    await page.goto(`${ucBaseUrl}/error?code=400`);

    await expect(page.getByRole('heading', { name: 'Something went wrong' })).toBeVisible();
    await expect(page.getByText('The request is invalid').first()).toBeVisible();
    await expect(page.getByRole('button', { name: 'Back' })).toBeVisible();
  });
});
