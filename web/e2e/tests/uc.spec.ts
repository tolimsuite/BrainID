import { expect, test } from '@playwright/test';

import { auditChromeButtons, auditPageButtons } from './button-audit';
import { expectNoConsoleErrors, watchConsole } from './helpers';

const pages: ReadonlyArray<{ path: string; anchor: string }> = [
  { path: '/account', anchor: '基本设置' },
  { path: '/account?type=security', anchor: '账户密码' },
  { path: '/account?type=bind', anchor: '账号绑定' }
];

const accountViews: ReadonlyArray<{ path: string; anchor: string }> = [
  { path: '/account?type=apps', anchor: '我的应用' },
  { path: '/apps', anchor: '应用中心' },
  { path: '/account?type=devices', anchor: '当前账号正在' },
  { path: '/account?type=loginRecords', anchor: '登录应用' }
];

test.describe('uc pages', () => {
  for (const { path, anchor } of pages) {
    test(`renders ${path}`, async ({ page }) => {
      const errors = watchConsole(page);

      await page.goto(path);
      await expect(page).toHaveURL(/\/account/);
      await expect(page.locator('body')).toContainText(anchor);
      await page.waitForLoadState('networkidle');

      expectNoConsoleErrors(errors);
    });
  }


  for (const { path, anchor } of accountViews) {
    test(`renders ${path}`, async ({ page }) => {
      const errors = watchConsole(page);

      await page.goto(path);
      await expect(page.locator('body')).toContainText(anchor);
      await page.waitForLoadState('networkidle');

      expectNoConsoleErrors(errors);
    });
  }

  test('switches between account and app center through the header capsule', async ({
    page
  }) => {
    const errors = watchConsole(page);

    await page.goto('/account');
    const navigation = page.getByRole('navigation', { name: '主导航' });
    await expect(navigation.getByRole('link', { name: '我的账户' })).toHaveAttribute(
      'aria-current',
      'page'
    );

    await navigation.getByRole('link', { name: '应用中心' }).click();
    await expect(page).toHaveURL(/\/apps$/);
    await expect(page.locator('body')).toContainText('应用中心');
    await expect(
      page.getByRole('navigation', { name: '主导航' }).getByRole('link', { name: '应用中心' })
    ).toHaveAttribute('aria-current', 'page');

    await page.getByRole('navigation', { name: '主导航' }).getByRole('link', { name: '我的账户' }).click();
    await expect(page).toHaveURL(/\/account/);
    await expect(page.locator('body')).toContainText('基本设置');
    await page.waitForLoadState('networkidle');

    expectNoConsoleErrors(errors);
  });

  test('renders the not-found page', async ({ page }) => {
    const errors = watchConsole(page);

    await page.goto('/no-such-page');
    await expect(page.getByText('页面不存在', { exact: true })).toBeVisible();

    expectNoConsoleErrors(errors);
  });

  test('clicks shared chrome buttons', async ({ page }) => {
    await auditChromeButtons(page, { sidebar: false, path: '/account?type=security' });
  });

  for (const { path } of pages) {
    test(`clicks every page button on ${path}`, async ({ page }, testInfo) => {
      await auditPageButtons(page, path, testInfo);
    });
  }
});
