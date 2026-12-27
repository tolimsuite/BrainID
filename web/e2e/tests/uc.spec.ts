import { expect, test } from '@playwright/test';

import { auditChromeButtons, auditPageButtons } from './button-audit';
import { expectNoConsoleErrors, watchConsole } from './helpers';

const pages: ReadonlyArray<{ path: string; anchor: string }> = [
  { path: '/account', anchor: '基本设置' },
  { path: '/account?type=security', anchor: '账户密码' },
  { path: '/account?type=bind', anchor: '账号绑定' }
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
