import AxeBuilder from '@axe-core/playwright';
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

async function expectNoViolations(page: Page) {
  const results = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa']).analyze();
  expect(results.violations).toEqual([]);
}

test.describe('user center accessibility', () => {
  test.use({ reducedMotion: 'reduce', locale: 'en-US', colorScheme: 'light' });

  test.beforeEach(async ({ page }) => {
    await stubSession(page);
  });

  test('profile page has no WCAG A/AA violations', async ({ page }) => {
    await page.route(pathIs('/uc/profile'), (route) => route.fulfill(json(profile)));

    await page.goto(`${ucBaseUrl}/profile`);

    await expect(page.getByRole('heading', { name: 'Profile' })).toBeVisible();
    await expect(page.getByLabel('Username')).toHaveValue('demo');

    await expectNoViolations(page);
  });

  test('password page has no WCAG A/AA violations', async ({ page }) => {
    await page.goto(`${ucBaseUrl}/password`);

    await expect(page.getByRole('heading', { name: 'Change password' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Change password' })).toBeVisible();

    await expectNoViolations(page);
  });

  test('tokens page has no WCAG A/AA violations', async ({ page }) => {
    await page.route(pathIs('/uc/tokens'), (route) =>
      route.fulfill(
        json({
          items: [
            {
              id: 'token-1',
              name: 'ci',
              tokenPrefix: 'bid',
              scopes: [],
              status: 'ACTIVE',
              expiresAt: '2026-06-30T12:00:00Z',
              lastUsed: '2026-02-01T08:30:00Z',
              createdDate: '2026-01-01T09:00:00Z'
            }
          ],
          page: 1,
          size: 50,
          total: 1
        })
      )
    );

    await page.goto(`${ucBaseUrl}/tokens`);

    await expect(page.getByRole('heading', { name: 'Personal access tokens' })).toBeVisible();
    await expect(page.getByText('ci', { exact: true })).toBeVisible();

    await expectNoViolations(page);
  });

  test('devices page has no WCAG A/AA violations', async ({ page }) => {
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
              name: 'Laptop',
              platform: 'macOS',
              trustState: 'trusted',
              lastSeen: '2026-02-01T08:30:00Z',
              createdDate: '2026-01-01T09:00:00Z'
            }
          ]
        })
      )
    );

    await page.goto(`${ucBaseUrl}/devices`);

    await expect(page.getByRole('heading', { name: 'Trusted devices' })).toBeVisible();
    await expect(page.getByText('Laptop', { exact: true })).toBeVisible();

    await expectNoViolations(page);
  });

  test('privacy page has no WCAG A/AA violations', async ({ page }) => {
    await page.route(pathIs('/uc/privacy/requests'), (route) =>
      route.fulfill(
        json({
          page: 1,
          size: 20,
          total: 1,
          rows: [
            {
              id: 'request-1',
              type: 'EXPORT',
              status: 'COMPLETED',
              requestedDate: '2026-01-10T10:00:00Z',
              completedDate: '2026-01-11T10:00:00Z'
            }
          ]
        })
      )
    );

    await page.goto(`${ucBaseUrl}/privacy`);

    await expect(page.getByRole('heading', { name: 'Privacy and data' })).toBeVisible();
    await expect(page.getByRole('table', { name: 'Request history' })).toBeVisible();

    await expectNoViolations(page);
  });

  test('two-factor page has no WCAG A/AA violations', async ({ page }) => {
    await page.route(pathIs('/uc/mfa'), (route) =>
      route.fulfill(json({ totpEnabled: false, digits: 6, period: 30, issuer: 'BrainID' }))
    );
    await page.route(pathIs('/uc/mfa/recovery-codes'), (route) =>
      route.fulfill(json({ remaining: 0 }))
    );

    await page.goto(`${ucBaseUrl}/mfa`);

    await expect(page.getByRole('heading', { name: 'Two-factor authentication' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Set up authenticator' })).toBeVisible();

    await expectNoViolations(page);
  });
});
