import { expect, test } from '@playwright/test';

import { expectNoConsoleErrors, watchConsole } from './helpers';

const pages: ReadonlyArray<{ path: string; anchor: string }> = [
  { path: '/account', anchor: '基本设置' },
  { path: '/account?type=security', anchor: '账户密码' },
  { path: '/account?type=bind', anchor: '账号绑定' }
];

test.describe('portal pages', () => {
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

  test('renders the session-expired page', async ({ page }) => {
    const errors = watchConsole(page);

    await page.goto('/session-expired');
    await expect(page.locator('.ant-modal-confirm-title')).toContainText('会话过期');

    expectNoConsoleErrors(errors);
  });

  test('renders the not-found page', async ({ page }) => {
    const errors = watchConsole(page);

    await page.goto('/no-such-page');
    await expect(page.getByText('页面不存在', { exact: true })).toBeVisible();

    expectNoConsoleErrors(errors);
  });
});
