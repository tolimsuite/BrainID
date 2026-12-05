import { expect, test, type Page } from '@playwright/test';

const baseUrl = process.env.E2E_MGPT_BASE_URL;
const portalBaseUrl = process.env.E2E_PORTAL_BASE_URL ?? 'http://localhost:4202';

function isPortalUrl(url: URL): boolean {
  const portal = new URL(portalBaseUrl);
  return (
    url.origin === portal.origin && (url.pathname === '/login/callback' || url.pathname === '/')
  );
}

async function signInThroughSso(page: Page) {
  await page.goto(baseUrl!);
  await expect(page).toHaveURL(/localhost:4200\/login/);
  await page.getByLabel('Username').fill('demo');
  await page.getByLabel('Password').fill('secret');
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page).toHaveURL(/localhost:4201\/dashboard$/);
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

async function seedExpiredAccessToken(
  page: Page,
  refreshToken: string,
  expiresInMs = 10 * 60 * 1000
) {
  await page.addInitScript(
    ({ token, expiresAt }) => {
      sessionStorage.setItem(
        'brainid.mgpt.session',
        JSON.stringify({
          accessToken: 'mock-access-token-expired',
          refreshToken: token,
          type: 'Bearer',
          expiresAt,
          authorities: ['ROLE_USER'],
          user: { id: 'mock-user', username: 'demo', displayName: '演示账号' }
        })
      );
    },
    { token: refreshToken, expiresAt: Date.now() + expiresInMs }
  );
}

test.describe('management console skeleton', () => {
  test.beforeAll(() => {
    if (!baseUrl) {
      throw new Error(
        'E2E_MGPT_BASE_URL is not configured; start the mock API and the mgpt dev server, then set it (for example http://localhost:4201)'
      );
    }
  });

  test('signs in through the SSO portal and opens a management module', async ({ page }) => {
    await signInThroughSso(page);
    await expect(page.getByRole('heading', { name: 'Dashboard' })).toBeVisible();
    await expect(page.getByText('Total users')).toBeVisible();
    await page.screenshot({
      path: 'test-results/mgpt-dashboard.png',
      fullPage: true,
      animations: 'disabled'
    });

    const sidebar = page.locator('[data-sidebar="sidebar"]');
    await sidebar.getByRole('link', { name: 'Applications' }).click();
    await expect(page).toHaveURL(/\/applications$/);
    await expect(page.getByRole('heading', { name: 'Applications' })).toBeVisible();
    await expect(page.getByText('BrainID SSO').first()).toBeVisible();

    await page.screenshot({ path: 'test-results/mgpt-skeleton.png', fullPage: true });

    await page.getByRole('button', { name: /演示账号/ }).click();
    await page.getByRole('menuitem', { name: 'Sign out' }).click();
    await expect(page).toHaveURL((url) => isPortalUrl(url) && url.pathname === '/');
  });

  test('opens the application portal without signing in again', async ({ page }) => {
    await signInThroughSso(page);

    await page.getByRole('button', { name: /演示账号/ }).click();
    await page.getByRole('menuitem', { name: 'Application portal' }).click();

    await expect(page).toHaveURL((url) => isPortalUrl(url) && url.pathname === '/');
    await expect(page.getByRole('heading', { name: 'Welcome back, 演示账号' })).toBeVisible();
  });

  test('completes a social login through the SSO portal', async ({ page }) => {
    await page.goto(baseUrl!);
    await expect(page).toHaveURL(/localhost:4200\/login/);
    await page.getByRole('button', { name: 'WeCom' }).click();
    await expect(page).toHaveURL(/localhost:4201\/dashboard$/);
    await expect(page.getByRole('heading', { name: 'Dashboard' })).toBeVisible();
  });

  test('keeps the session after a page reload', async ({ page }) => {
    await signInThroughSso(page);
    await expect(page.getByRole('heading', { name: 'Dashboard' })).toBeVisible();

    await page.reload();
    await expect(page).toHaveURL(/localhost:4201\/dashboard$/);
    await expect(page.getByRole('heading', { name: 'Dashboard' })).toBeVisible();
  });

  test('refreshes an expired access token and replays the request', async ({ page }) => {
    await seedExpiredAccessToken(page, 'mock-refresh-token');
    await page.goto(`${baseUrl}/dashboard`);
    await expect(page.getByRole('heading', { name: 'Dashboard' })).toBeVisible();

    const accessToken = await page.evaluate(() => {
      const raw = sessionStorage.getItem('brainid.mgpt.session');
      return raw ? JSON.parse(raw).accessToken : null;
    });
    expect(accessToken).toBe('mock-access-token');
  });

  test('proactively refreshes a token that is about to expire', async ({ page }) => {
    await seedExpiredAccessToken(page, 'mock-refresh-token', 5_000);
    const staleRequests: string[] = [];
    page.on('request', (request) => {
      if (
        request.url().includes('/dashboard') &&
        (request.headers().authorization ?? '').includes('mock-access-token-expired')
      ) {
        staleRequests.push(request.url());
      }
    });

    await page.goto(`${baseUrl}/dashboard`);
    await expect(page.getByRole('heading', { name: 'Dashboard' })).toBeVisible();
    expect(staleRequests).toHaveLength(0);
  });

  test('clears the session and returns to sign-in when refresh fails', async ({ page }) => {
    await seedExpiredAccessToken(page, 'broken-refresh-token');
    await page.goto(`${baseUrl}/dashboard`);
    await expect(page).toHaveURL(/localhost:4200\/login\?redirect_uri=[^&]+&handoff=congress/);
    await expect(page.getByRole('button', { name: 'Sign in' })).toBeVisible();
  });

  test('ignores an invalid congress when the local session is still valid', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/login/callback?congress=invalid-congress`);
    await expect(page).toHaveURL(/localhost:4201\/dashboard$/);
    await expect(page.getByRole('heading', { name: 'Dashboard' })).toBeVisible();
  });

  test('renders only the sign-in methods reported by the backend', async ({ page }) => {
    await disableRememberMe(page);
    await page.route('**/sign/login/get', async (route) => {
      const response = await route.fetch();
      const body = (await response.json()) as { data?: Record<string, unknown> };
      body.data = {
        ...(body.data ?? {}),
        mfaEnabled: false,
        phoneLoginEnabled: false,
        socialProviders: [],
        qrEnabled: false
      };
      await route.fulfill({ response, json: body });
    });
    const qrRequests: string[] = [];
    page.on('request', (request) => {
      if (request.url().includes('/sign/logon/qrcode')) {
        qrRequests.push(request.url());
      }
    });

    await page.goto('http://localhost:4200/login');
    await expect(page.getByRole('tab', { name: 'Phone' })).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'WeCom' })).toHaveCount(0);
    await expect(page.getByText('Scan to sign in')).toHaveCount(0);
    await expect(
      page.getByText('Multi-factor authentication is not enabled for this organization.')
    ).toBeVisible();

    await page.getByLabel('Username').fill('demo');
    await page.getByLabel('Password').fill('secret');
    await page.getByRole('button', { name: 'Sign in' }).click();
    await expect(page).toHaveURL((url) => isPortalUrl(url));
    expect(qrRequests).toHaveLength(0);
  });

  test('keeps social sign-in available when QR sign-in is disabled', async ({ page }) => {
    await disableRememberMe(page);
    await page.route('**/sign/login/get', async (route) => {
      const response = await route.fetch();
      const body = (await response.json()) as { data?: Record<string, unknown> };
      body.data = {
        ...(body.data ?? {}),
        qrEnabled: false,
        socialProviders: ['wecom']
      };
      await route.fulfill({ response, json: body });
    });

    await page.goto('http://localhost:4200/login');
    await expect(page.getByText('Scan to sign in')).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'WeCom' })).toBeVisible();
  });

  test('rejects an untrusted login redirect with a persistent error', async ({ page }) => {
    await disableRememberMe(page);
    await page.goto(
      'http://localhost:4200/login?redirect_uri=https%3A%2F%2Fevil.example.com%2Fcallback'
    );
    await page.getByLabel('Username').fill('demo');
    await page.getByLabel('Password').fill('secret');
    await page.getByRole('button', { name: 'Sign in' }).click();

    await expect(page).toHaveURL(/localhost:4200\/error\?code=400/);
    await expect(
      page
        .locator('main')
        .getByText(
          'The sign-in redirect address is not trusted. Start sign-in from your application again.'
        )
    ).toBeVisible();
    await expect(page.getByRole('button', { name: 'Back to sign in' })).toBeVisible();
  });

  test('shows a persistent reason when the congress handoff is forbidden', async ({ page }) => {
    await disableRememberMe(page);
    await page.route('**/sign/login/congress*', (route) =>
      route.fulfill({
        status: 403,
        contentType: 'application/problem+json',
        body: JSON.stringify({
          type: 'about:blank',
          title: 'Forbidden',
          status: 403,
          detail: 'Administrator role required',
          code: 'FORBIDDEN'
        })
      })
    );
    await page.goto(
      'http://localhost:4200/login?redirect_uri=http%3A%2F%2Flocalhost%3A4201%2Flogin%2Fcallback&handoff=congress'
    );
    await page.getByLabel('Username').fill('demo');
    await page.getByLabel('Password').fill('secret');
    await page.getByRole('button', { name: 'Sign in' }).click();

    await expect(page).toHaveURL(/localhost:4200\/login\/handoff/);
    await expect(
      page.getByText(
        'This account is not allowed to access the management console. Sign in with an administrator account.'
      )
    ).toBeVisible();
    await expect(page.getByRole('button', { name: 'Back to sign in' })).toBeVisible();
  });

  test('calls the server sign-out endpoint even without a local session', async ({ page }) => {
    let calls = 0;
    page.on('request', (request) => {
      if (request.url().includes('/sign/logout')) {
        calls += 1;
      }
    });

    await page.goto('http://localhost:4200/logout');
    await expect(page).toHaveURL((url) => isPortalUrl(url) && url.pathname === '/');
    expect(calls).toBeGreaterThan(0);
  });

  test('keeps the failure state and retries when sign-out fails', async ({ page }) => {
    let calls = 0;
    await page.route('**/sign/logout', (route) => {
      calls += 1;
      return route.fulfill({
        status: 500,
        contentType: 'application/problem+json',
        body: JSON.stringify({
          type: 'about:blank',
          title: 'Server Error',
          status: 500,
          detail: 'Sign-out failed',
          code: 'INTERNAL_ERROR'
        })
      });
    });

    await page.goto('http://localhost:4200/logout');
    await expect(page.getByText('Sign-out not confirmed')).toBeVisible();
    const before = calls;
    await page.getByRole('button', { name: 'Retry sign-out' }).click();
    await expect.poll(() => calls).toBeGreaterThan(before);
    await expect(page.getByText('Sign-out not confirmed')).toBeVisible();
  });

  test('loads the organization list from the mock api', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/organizations`);
    await expect(page.getByRole('heading', { name: /Organizations|组织/ })).toBeVisible();
    await expect(page.getByText('Headquarters').first()).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-organizations.png', fullPage: true });
  });

  test('shows a friendly message when deleting an organization with children', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/organizations`);

    const row = page.getByRole('row', { name: /Headquarters/ }).first();
    await row.getByRole('button', { name: 'Delete' }).click();
    const dialog = page.getByRole('alertdialog');
    await expect(dialog).toBeVisible();
    await dialog.getByRole('button', { name: 'Delete' }).click();

    await expect(
      page.getByText('This organization has sub-organizations. Delete or move them first.')
    ).toBeVisible();
  });

  test('covers the viewport with the dialog backdrop', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/organizations`);
    await page.getByRole('button', { name: /New organization|新建组织/ }).click();

    const backdrop = page.locator('[data-slot="dialog-backdrop"]');
    await expect(backdrop).toBeVisible();
    await expect
      .poll(() =>
        page.evaluate(() =>
          document
            .elementFromPoint(window.innerWidth - 40, window.innerHeight - 2)
            ?.getAttribute('data-slot')
        )
      )
      .toBe('dialog-backdrop');

    const box = await backdrop.boundingBox();
    expect(box).not.toBeNull();
    expect(box!.y).toBe(0);
    expect(box!.height).toBeGreaterThanOrEqual((page.viewportSize()?.height ?? 0) - 1);
  });

  test('loads the user list from the mock api', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/identity`);
    await expect(page.getByRole('heading', { name: /Users|用户/ })).toBeVisible();
    await expect(page.getByText('Alice Chen').first()).toBeVisible();
    await page.getByRole('checkbox', { name: 'Select 系统管理员' }).click();
    await expect(page.getByText('1 selected')).toBeVisible();
    await page.getByRole('button', { name: 'Bulk add' }).click();
    await expect(page.getByText('Bulk add users')).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-users.png', fullPage: true });
  });

  test('paginates the user list and resets to the first page when the page size changes', async ({
    page
  }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/identity`);
    await expect(page.getByRole('heading', { name: /Users|用户/ })).toBeVisible();
    await expect(page.getByText('Page 1 of 2 · 25 records')).toBeVisible();
    await expect(page.getByText('admin@brainid.test')).toBeVisible();

    await page.getByRole('button', { name: 'Next' }).click();
    await expect(page.getByText('Page 2 of 2 · 25 records')).toBeVisible();
    await expect(page.getByText('user-21@brainid.test')).toBeVisible();
    await expect(page.getByText('admin@brainid.test')).toHaveCount(0);

    await page.getByRole('combobox').nth(1).click();
    await page.getByRole('option', { name: '10', exact: true }).click();
    await expect(page.getByText('Page 1 of 3 · 25 records')).toBeVisible();
    await expect(page.getByText('user-21@brainid.test')).toHaveCount(0);
  });

  test('resets to the first page when the status filter or the search changes', async ({
    page
  }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/identity`);
    await expect(page.getByText('Page 1 of 2 · 25 records')).toBeVisible();

    await page.getByRole('button', { name: 'Next' }).click();
    await expect(page.getByText('Page 2 of 2 · 25 records')).toBeVisible();

    await page.getByRole('combobox').first().click();
    await page.getByRole('option', { name: 'Disabled' }).click();
    await expect(page.getByText('Page 1 of 1 · 1 records')).toBeVisible();
    await expect(page.getByText('carol@brainid.test')).toBeVisible();

    await page.getByRole('combobox').first().click();
    await page.getByRole('option', { name: 'All statuses' }).click();
    await expect(page.getByText('Page 1 of 2 · 25 records')).toBeVisible();
    await page.getByRole('button', { name: 'Next' }).click();
    await expect(page.getByText('Page 2 of 2 · 25 records')).toBeVisible();

    await page.getByPlaceholder('Search by username').fill('alice');
    await page.getByRole('button', { name: 'Search', exact: true }).click();
    await expect(page.getByText('Page 1 of 1 · 1 records')).toBeVisible();
    await expect(page.getByText('alice@brainid.test')).toBeVisible();
  });

  test('loads the group list from the mock api', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/groups`);
    await expect(page.getByRole('heading', { name: /Groups|用户组/ })).toBeVisible();
    await expect(page.getByText('研发团队').first()).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-groups.png', fullPage: true });
  });

  test('loads the group member list from the mock api', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/group-members`);
    await expect(page.getByRole('heading', { name: /Group Members|用户组成员/ })).toBeVisible();
    await page.getByRole('combobox').first().click();
    await page.getByRole('option', { name: '研发团队' }).click();
    await expect(page.getByText('研发团队').first()).toBeVisible();
    await page.getByRole('button', { name: 'Add members' }).click();
    await expect(page.getByText('Add group members').first()).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-group-members.png', fullPage: true });
  });

  test('loads the application list from the mock api', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/applications`);
    await expect(page.getByRole('heading', { name: /Applications|应用管理/ })).toBeVisible();
    await expect(page.getByText('BrainID SSO').first()).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-applications.png', fullPage: true });
  });

  test('loads the role list from the mock api', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/roles`);
    await expect(page.getByRole('heading', { name: /Roles|角色/ })).toBeVisible();
    await expect(page.getByText('审计员').first()).toBeVisible();
    await page.getByRole('button', { name: 'Role members' }).first().click();
    await expect(page.getByText('Role members').first()).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-roles.png', fullPage: true });
  });

  test('loads the permission catalog from the mock api', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/permissions`);
    await expect(page.getByRole('heading', { name: /Permission Catalog|权限目录/ })).toBeVisible();
    await expect(page.getByText('统一登录页').first()).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-permissions.png', fullPage: true });
  });

  test('loads the access control list from the mock api', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/access`);
    await expect(page.getByRole('heading', { name: /Access Control|访问控制/ })).toBeVisible();
    await expect(page.getByText('BrainID SSO').first()).toBeVisible();

    await page.getByRole('combobox').first().click();
    await page.getByRole('option', { name: 'Group' }).click();
    await page.getByRole('combobox').nth(1).click();
    await page.getByRole('option', { name: '研发团队' }).click();
    await expect(page.getByText('Order Center').first()).toBeVisible();

    await page.getByRole('button', { name: /Add app access|添加应用访问/ }).click();
    await expect(page.getByText(/Add app access|添加应用访问/).first()).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-access.png', fullPage: true });
    await page.getByRole('button', { name: /^(Cancel|取消)$/ }).click();

    await page.getByRole('combobox').first().click();
    await page.getByRole('option', { name: 'Organization' }).click();
    await page.getByRole('combobox').nth(1).click();
    await page.getByRole('option', { name: '研发中心' }).click();
    await page.getByRole('checkbox', { name: /Include child organizations|包含下级组织/ }).click();
    await expect(page.getByText('BrainID SSO').first()).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-access-org.png', fullPage: true });
  });

  test('loads the sessions from the mock api', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/sessions`);
    await expect(page.getByRole('heading', { name: /Sessions|会话管理/ })).toBeVisible();
    await expect(page.getByText('Alice Chen').first()).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-sessions.png', fullPage: true });

    await page.getByRole('combobox').first().click();
    await page.getByRole('option', { name: /Social login|社交登录/ }).click();
    await expect(page.getByText('Alice Chen').first()).toBeVisible();
    await expect(page.getByText('Bob Liu')).toHaveCount(0);

    await page
      .getByRole('button', { name: /Terminate|强制下线/ })
      .first()
      .click();
    await expect(page.getByRole('alertdialog')).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-sessions-terminate.png', fullPage: true });
  });

  test('loads the synchronizers from the mock api', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/synchronization`);
    await expect(page.getByRole('heading', { name: /Synchronizers|同步器管理/ })).toBeVisible();
    await expect(page.getByText('LDAP 研发目录同步').first()).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-synchronizers.png', fullPage: true });

    await page.getByRole('combobox').first().click();
    await page.getByRole('option', { name: /WeCom|企业微信/ }).click();
    await expect(page.getByText('企业微信通讯录同步').first()).toBeVisible();
    await expect(page.getByText('LDAP 研发目录同步')).toHaveCount(0);

    await page.getByRole('combobox').first().click();
    await page.getByRole('option', { name: /All sources|全部来源/ }).click();
    await page
      .getByRole('button', { name: /Run now|立即同步/ })
      .first()
      .click();
    await expect(page.getByRole('alertdialog')).toBeVisible();
    await page
      .getByRole('alertdialog')
      .getByRole('button', { name: /^(Cancel|取消)$/ })
      .click();

    await page.getByRole('button', { name: /New synchronizer|新建同步器/ }).click();
    await expect(page.getByRole('dialog')).toBeVisible();
    await expect(page.getByLabel(/Name|名称/).first()).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-synchronizers-dialog.png', fullPage: true });
  });

  test('loads the connectors from the mock api', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/connectors`);
    await expect(page.getByRole('heading', { name: /Connectors|连接器管理/ })).toBeVisible();
    await expect(page.getByText('HR 系统连接器').first()).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-connectors.png', fullPage: true });

    await page.getByRole('combobox').first().click();
    await page.getByRole('option', { name: /Disabled|停用/ }).click();
    await expect(page.getByText('旧版 OA 连接器').first()).toBeVisible();
    await expect(page.getByText('HR 系统连接器')).toHaveCount(0);

    await page.getByRole('button', { name: /New connector|新建连接器/ }).click();
    const dialog = page.getByRole('dialog');
    await expect(dialog).toBeVisible();
    await dialog.getByLabel(/Name|名称/).fill('E2E 连接器');
    await page.screenshot({ path: 'test-results/mgpt-connectors-dialog.png', fullPage: true });
    await dialog.getByRole('button', { name: /^(Save|保存)$/ }).click();
    await expect(page.getByText(/Connector created|连接器已创建/)).toBeVisible();

    await page.getByRole('combobox').first().click();
    await page.getByRole('option', { name: /All statuses|全部状态/ }).click();
    const row = page.getByRole('row', { name: /E2E 连接器/ });
    await expect(row).toBeVisible();
    await row.getByRole('button', { name: /^(Delete|删除)$/ }).click();
    await page
      .getByRole('alertdialog')
      .getByRole('button', { name: /^(Delete|删除)$/ })
      .click();
    await expect(page.getByText(/Connector deleted|连接器已删除/)).toBeVisible();
  });

  test('loads the social services from the mock api', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/settings/social`);
    await expect(page.getByRole('heading', { name: /Social Services|社交服务/ })).toBeVisible();
    await expect(page.getByText('企业微信').first()).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-social-services.png', fullPage: true });

    await page.getByRole('combobox').first().click();
    await page.getByRole('option', { name: /Feishu|飞书/ }).click();
    await expect(page.getByText('飞书').first()).toBeVisible();
    await expect(page.getByText('企业微信')).toHaveCount(0);

    await page.getByRole('button', { name: /New social service|新建社交服务/ }).click();
    await expect(page.getByRole('dialog')).toBeVisible();
    await expect(page.getByLabel(/Display name|显示名称/)).toBeVisible();
    await page.screenshot({
      path: 'test-results/mgpt-social-services-dialog.png',
      fullPage: true,
      animations: 'disabled'
    });
    await page.getByRole('button', { name: /^(Cancel|取消)$/ }).click();
  });

  test('loads the LDAP settings from the mock api', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/settings/ldap`);
    await expect(page.getByRole('heading', { name: /LDAP Settings|LDAP 配置/ })).toBeVisible();
    await expect(page.getByLabel(/Provider URL/)).toHaveValue('ldap://ldap.brainid.test:389');
    await page.screenshot({ path: 'test-results/mgpt-ldap-settings.png', fullPage: true });

    await page.getByRole('button', { name: /Test connection|测试连接/ }).click();
    await expect(page.getByText(/LDAP connection test succeeded|LDAP 连接测试通过/)).toBeVisible();
    await page.getByRole('button', { name: /^Save|^保存$/ }).click();
    await expect(page.getByText(/LDAP settings saved|LDAP 配置已保存/)).toBeVisible();
  });

  test('loads the email settings from the mock api', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/settings/email`);
    await expect(page.getByRole('heading', { name: /Email Settings|邮件配置/ })).toBeVisible();
    await expect(page.getByLabel(/SMTP host|SMTP 主机/)).toHaveValue('smtp.brainid.test');
    await page.screenshot({ path: 'test-results/mgpt-email-settings.png', fullPage: true });

    await page.getByRole('button', { name: /^Save|^保存$/ }).click();
    await expect(page.getByText(/Email settings saved|邮件配置已保存/)).toBeVisible();
  });

  test('loads the SMS settings from the mock api', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/settings/sms`);
    await expect(page.getByRole('heading', { name: /SMS Settings|短信服务/ })).toBeVisible();
    await expect(page.getByLabel(/App Key/)).toHaveValue('LTAI5tMockKey');
    await page.screenshot({ path: 'test-results/mgpt-sms-settings.png', fullPage: true });

    await page.getByRole('combobox').first().click();
    await page.getByRole('option', { name: /Tencent Cloud SMS|腾讯云短信/ }).click();
    await expect(page.getByLabel(/SdkAppId/)).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-sms-settings-tencent.png', fullPage: true });

    await page.getByRole('combobox').first().click();
    await page.getByRole('option', { name: /Aliyun SMS|阿里云短信/ }).click();
    await page.getByRole('button', { name: /^Save|^保存$/ }).click();
    await expect(page.getByText(/SMS settings saved|短信服务配置已保存/)).toBeVisible();
  });

  test('loads the password policy from the mock api', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/settings/password-policy`);
    await expect(page.getByRole('heading', { name: /Password Policy|密码策略/ })).toBeVisible();
    await expect(page.getByLabel(/Minimum length|最小长度/)).toHaveValue('8');
    await expect(page.getByLabel(/Maximum character repeats|字符最大重复次数/)).toHaveValue('3');
    await page.screenshot({ path: 'test-results/mgpt-password-policy.png', fullPage: true });

    await page.getByRole('button', { name: /^Save|^保存$/ }).click();
    await expect(page.getByText(/Password policy saved|密码策略已保存/)).toBeVisible();
  });

  test('loads the login logs from the mock api', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/logs/login`);
    await expect(page.getByRole('heading', { name: /Login Logs|登录日志/ })).toBeVisible();
    await expect(page.getByText('Alice Chen').first()).toBeVisible();
    await expect(page.getByText(/密码错误|Password error/).first()).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-login-logs.png', fullPage: true });

    await page.getByPlaceholder(/Search usernames|搜索用户名/).fill('alice');
    await page.getByRole('button', { name: /^(Search|搜索)$/ }).click();
    await expect(page.getByText('Alice Chen').first()).toBeVisible();
    await expect(page.getByText('系统管理员')).toHaveCount(0);

    await page.getByRole('button', { name: /Select date range|选择日期范围/ }).click();
    await expect(page.getByRole('dialog')).toBeVisible();
    await page.screenshot({
      path: 'test-results/mgpt-login-logs-date-range.png',
      animations: 'disabled'
    });
    await page.keyboard.press('Escape');
    await expect(page.getByRole('dialog')).toHaveCount(0);
  });

  test('loads the access logs from the mock api', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/logs/access`);
    await expect(page.getByRole('heading', { name: /Access Logs|访问日志/ })).toBeVisible();
    await expect(page.getByText('Order Center').first()).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-access-logs.png', fullPage: true });
  });

  test('loads the synchronizer logs from the mock api', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/logs/synchronizer`);
    await expect(page.getByRole('heading', { name: /Synchronizer Logs|同步器日志/ })).toBeVisible();
    await expect(page.getByText('LDAP 研发目录同步').first()).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-synchronizer-logs.png', fullPage: true });

    await page.getByRole('combobox').first().click();
    await page.getByRole('option', { name: /Failed|失败/ }).click();
    await expect(page.getByText('企业微信通讯录同步').first()).toBeVisible();
    await expect(page.getByText('LDAP 研发目录同步')).toHaveCount(0);
  });

  test('loads the connector logs from the mock api', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/logs/connector`);
    await expect(page.getByRole('heading', { name: /Connector Logs|连接器日志/ })).toBeVisible();
    await expect(page.getByText('HR 系统连接器').first()).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-connector-logs.png', fullPage: true });

    await page.getByRole('combobox').first().click();
    await page.getByRole('option', { name: /Failed|失败/ }).click();
    await expect(page.getByText('账号不存在，拒绝登录').first()).toBeVisible();
    await expect(page.getByText('HR 系统连接器')).toHaveCount(0);
  });

  test('loads the system logs and opens the detail dialog', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/logs/system`);
    await expect(page.getByRole('heading', { name: /System Logs|系统日志/ })).toBeVisible();
    await expect(page.getByText('Alice Chen[alice]').first()).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-system-logs.png', fullPage: true });

    await page
      .getByRole('button', { name: /View details|查看详情/ })
      .first()
      .click();
    await expect(page.getByRole('dialog')).toBeVisible();
    await expect(page.getByText(/"username": "alice"/)).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-system-logs-detail.png', fullPage: true });
    await page.keyboard.press('Escape');
  });

  test('loads the institution settings from the mock api', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/settings`);
    await expect(
      page.getByRole('heading', { name: /Institution Settings|机构配置/ })
    ).toBeVisible();
    await expect(page.getByLabel(/Institution name|机构名称/)).toHaveValue('BrainID');
    await expect(page.getByText(/Branding & domains|品牌与域名/)).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-institution-settings.png', fullPage: true });

    await page.getByRole('button', { name: /^Save|^保存$/ }).click();
    await expect(page.getByText(/Institution settings saved|机构配置已保存/)).toBeVisible();
  });

  test('does not expose the storage settings entry', async ({ page }) => {
    await signInThroughSso(page);
    const sidebar = page.locator('[data-sidebar="sidebar"]');
    await expect(sidebar.getByRole('link', { name: /Storage|存储/ })).toHaveCount(0);

    await page.goto(`${baseUrl}/settings/storage`);
    await expect(page).toHaveURL(/\/error\?code=404$/);
    await expect(
      page.getByText(/The page does not exist or has been removed|页面不存在或已被移除/)
    ).toBeVisible();
  });

  test('loads the data policies from the mock api', async ({ page }) => {
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/data-policies`);
    await expect(page.getByRole('heading', { name: /Data Policies|数据策略/ })).toBeVisible();
    await page.getByRole('combobox').first().click();
    await page.getByRole('option', { name: 'Order Center' }).click();
    await expect(page.getByText('orders', { exact: true }).first()).toBeVisible();
    await page.getByRole('button', { name: /New policy|新建策略/ }).click();
    await expect(page.getByText(/New data policy|新建数据策略/).first()).toBeVisible();
    await page.screenshot({ path: 'test-results/mgpt-data-policies.png', fullPage: true });

    await page.getByLabel(/Dataset|数据集/).fill('orders_archive');
    await page.getByRole('dialog').getByRole('combobox').nth(1).click();
    await page.getByRole('option', { name: '研发团队' }).click();
    await page.getByRole('button', { name: /^(Save|保存)$/ }).click();
    await expect(page.getByText(/Data policy created|数据策略已创建/)).toBeVisible();
    await expect(page.getByText('orders_archive').first()).toBeVisible();
  });

  test('keeps the data policy dialog inside a short viewport', async ({ page }) => {
    await page.setViewportSize({ width: 900, height: 420 });
    await signInThroughSso(page);
    await page.goto(`${baseUrl}/data-policies`);
    await expect(page.getByRole('heading', { name: /Data Policies|数据策略/ })).toBeVisible();
    await page.getByRole('button', { name: /New policy|新建策略/ }).click();

    const dialog = page.getByRole('dialog');
    await expect(dialog).toBeVisible();
    const box = await dialog.boundingBox();
    expect(box).not.toBeNull();
    expect(box!.y).toBeGreaterThanOrEqual(0);
    expect(box!.y + box!.height).toBeLessThanOrEqual(421);

    await dialog
      .locator('form > div')
      .first()
      .evaluate((node) => {
        node.scrollTop = node.scrollHeight;
      });
    await page.screenshot({ path: 'test-results/mgpt-data-policies-dialog-compact.png' });
  });

  test('opens the sidebar navigation on a narrow viewport', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await signInThroughSso(page);

    await expect(page.getByRole('dialog')).toHaveCount(0);
    await page.getByRole('button', { name: 'Open navigation' }).click();
    await expect(page.getByRole('dialog')).toBeVisible();

    await page.getByRole('dialog').getByRole('button', { name: 'Identity Control' }).click();
    await page.getByRole('dialog').getByRole('link', { name: 'Users' }).click();
    await expect(page).toHaveURL(/\/identity$/);
    await expect(page.getByRole('dialog')).toHaveCount(0);
  });
});
