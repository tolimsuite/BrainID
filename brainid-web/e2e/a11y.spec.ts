import AxeBuilder from '@axe-core/playwright';
import { expect, test, type Page } from '@playwright/test';

const oauthBaseUrl = process.env.E2E_BASE_URL ?? 'http://localhost:4200';

function envelope(data: unknown): string {
  return JSON.stringify({ code: 0, message: 'ok', data });
}

function mockToken() {
  return {
    twoFactor: 0,
    ticket: 'mock-ticket',
    type: 'Bearer',
    token: 'mock-access-token',
    expired: 3600,
    id: 'mock-user',
    username: 'demo',
    displayName: '演示账号',
    authorities: ['ROLE_USER']
  };
}

async function expectNoViolations(page: Page) {
  const results = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa']).analyze();
  expect(results.violations).toEqual([]);
}

test.describe('OAuth accessibility', () => {
  test.use({ reducedMotion: 'reduce' });

  test('sign-in page has no WCAG A/AA violations', async ({ page }) => {
    await page.goto(`${oauthBaseUrl}/login`);
    await expect(page.getByRole('heading', { name: 'Welcome to BrainID' })).toBeVisible();

    await expectNoViolations(page);
  });

  test('two-factor page has no WCAG A/AA violations', async ({ page }) => {
    await page.addInitScript(() => {
      sessionStorage.setItem(
        'brainid.oauth.pending-mfa',
        JSON.stringify({ token: 'pending-token', twoFactor: 1, rememberMe: false })
      );
    });
    await page.goto(`${oauthBaseUrl}/login/mfa`);
    await expect(page.getByRole('heading', { name: 'Two-factor verification' })).toBeVisible();

    await expectNoViolations(page);
  });

  test('invitation page has no WCAG A/AA violations', async ({ page }) => {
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
    await page.goto(`${oauthBaseUrl}/invitation?token=valid-token`);
    await expect(page.getByRole('heading', { name: 'Accept your invitation' })).toBeVisible();

    await expectNoViolations(page);
  });

  test('device approval page has no WCAG A/AA violations', async ({ page }) => {
    await page.route('**/sign/login/session', (route) =>
      route.fulfill({ status: 200, contentType: 'application/json', body: envelope(mockToken()) })
    );
    await page.route('**/sign/device**', (route) =>
      route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          userCode: 'BCZDFGHJ',
          clientId: 'cli',
          clientName: 'Test CLI',
          status: 'PENDING',
          scopes: ['openid']
        })
      })
    );
    await page.goto(`${oauthBaseUrl}/device?user_code=BCZDFGHJ`);
    await expect(page.getByRole('heading', { name: 'Authorize this device' })).toBeVisible();

    await expectNoViolations(page);
  });
});
