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
  emailVerified: true,
  mobile: '+86 138 0000 0000',
  mobileVerified: false
};

async function expectNoViolations(page: Page) {
  const results = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa']).analyze();
  expect(results.violations).toEqual([]);
}

test.describe('user center feature accessibility', () => {
  test.use({ reducedMotion: 'reduce', locale: 'en-US', colorScheme: 'light' });

  test.beforeEach(async ({ page }) => {
    await stubSession(page);
  });

  test('overview page has no WCAG A/AA violations', async ({ page }) => {
    await page.route(pathIs('/uc/profile'), (route) => route.fulfill(json(profile)));
    await page.route(pathIs('/uc/mfa'), (route) =>
      route.fulfill(
        json({ totpEnabled: true, digits: 6, period: 30, issuer: 'BrainID', recoveryRemaining: 5 })
      )
    );
    await page.route(pathIs('/uc/passkeys'), (route) =>
      route.fulfill(
        json([
          { id: 'pk-1', credentialId: 'cred-1', displayName: 'MacBook Touch ID' },
          { id: 'pk-2', credentialId: 'cred-2', displayName: 'YubiKey 5C' }
        ])
      )
    );
    await page.route(pathIs('/uc/devices'), (route) =>
      route.fulfill(
        json({
          page: 1,
          size: 5,
          total: 2,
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
    await page.route(pathIs('/uc/tokens'), (route) =>
      route.fulfill(
        json({
          page: 0,
          size: 5,
          total: 1,
          items: [
            {
              id: 'token-1',
              name: 'Deploy token',
              tokenPrefix: 'bid',
              scopes: [],
              status: 'ACTIVE',
              expiresAt: '2026-06-30T12:00:00Z',
              createdDate: '2026-01-01T09:00:00Z'
            }
          ]
        })
      )
    );

    await page.goto(`${ucBaseUrl}/`);

    await expect(page.getByRole('heading', { name: 'Overview' })).toBeVisible();
    await expect(page.getByText('Demo User')).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Quick actions' })).toBeVisible();

    await expectNoViolations(page);
  });

  test('profile contact section has no WCAG A/AA violations', async ({ page }) => {
    await page.route(pathIs('/uc/profile'), (route) => route.fulfill(json(profile)));

    await page.goto(`${ucBaseUrl}/profile`);

    await expect(page.getByRole('heading', { name: 'Profile' })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Contact information' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Change email' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Change mobile' })).toBeVisible();

    await expectNoViolations(page);
  });

  test('mfa recovery section has no WCAG A/AA violations', async ({ page }) => {
    await page.route(pathIs('/uc/mfa'), (route) =>
      route.fulfill(
        json({ totpEnabled: true, digits: 6, period: 30, issuer: 'BrainID', recoveryRemaining: 3 })
      )
    );

    await page.goto(`${ucBaseUrl}/mfa`);

    await expect(page.getByRole('heading', { name: 'Recovery codes' })).toBeVisible();
    await expect(page.getByText('3 recovery codes remaining')).toBeVisible();

    await expectNoViolations(page);
  });

  test('tokens filter bar has no WCAG A/AA violations', async ({ page }) => {
    await page.route(pathIs('/uc/tokens'), (route) =>
      route.fulfill(
        json({
          page: 0,
          size: 50,
          total: 1,
          items: [
            {
              id: 'token-1',
              name: 'ci',
              tokenPrefix: 'bid',
              scopes: [],
              status: 'ACTIVE',
              expiresAt: '2026-06-30T12:00:00Z',
              createdDate: '2026-01-01T09:00:00Z'
            }
          ]
        })
      )
    );

    await page.goto(`${ucBaseUrl}/tokens`);

    await expect(page.getByRole('heading', { name: 'Personal access tokens' })).toBeVisible();
    await expect(page.getByRole('searchbox', { name: 'Search' })).toBeVisible();
    await expect(page.getByRole('combobox', { name: 'Status' })).toBeVisible();

    await expectNoViolations(page);
  });
});
