import { expect, test } from '@playwright/test';

import { expectNoConsoleErrors, watchConsole } from './helpers';

const pages: ReadonlyArray<{ path: string; anchor: string }> = [
  { path: '/dashboard', anchor: '今日认证次数' },
  { path: '/account/user', anchor: '包含节点下全部账户' },
  { path: '/account/user-group', anchor: '新增用户组' },
  { path: '/account/identity-source', anchor: '身份源列表' },
  { path: '/authn/identity-provider', anchor: '提供商列表' },
  { path: '/app/list', anchor: '添加应用' },
  { path: '/app/create', anchor: '标准协议' },
  { path: '/app/group', anchor: '创建分组' },
  { path: '/audit', anchor: '管理员行为' },
  { path: '/monitor/session', anchor: '会话 ID' },
  { path: '/security/setting', anchor: '用户并发数' },
  { path: '/security/password-policy', anchor: '密码长度限制' },
  { path: '/security/administrator', anchor: '系统管理员负责' },
  { path: '/setting/message', anchor: '邮件模版' },
  { path: '/setting/geoip', anchor: 'IP地理库' },
  { path: '/setting/storage', anchor: '存储提供商' }
];

test.describe('console pages', () => {
  for (const { path, anchor } of pages) {
    test(`renders ${path}`, async ({ page }) => {
      const errors = watchConsole(page);

      await page.goto(path);
      await expect(page).not.toHaveURL(/\/login/);
      await expect(page.locator('main')).toContainText(anchor);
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
