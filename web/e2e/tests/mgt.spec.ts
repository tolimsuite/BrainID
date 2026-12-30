import { expect, test } from '@playwright/test';
import type { Page } from '@playwright/test';
import { apiBasePath } from '@brainid/api-client';

import { auditActionLinks, auditChromeButtons, auditPageButtons } from './button-audit';
import { expectNoConsoleErrors, watchConsole } from './helpers';

async function createAppFromTemplate(page: Page): Promise<void> {
  await page.goto('/app/create');
  const template = page.locator('.brainid-create-app-item-content-wrapper').first();
  await expect(template).toBeVisible();
  await template.click();
  const dialog = page.getByRole('dialog');
  await expect(dialog).toBeVisible();
  await dialog.getByPlaceholder('请输入应用名称').fill(`e2e-app-${Date.now()}`);
  await dialog.getByRole('button', { name: /^确\s*定$/ }).click();
  await expect(dialog).toBeHidden();
  const successDialog = page.locator('.ant-modal-confirm-success');
  await expect(successDialog).toBeVisible();
  await successDialog.getByRole('button', { name: '完善配置' }).click();
  await expect(page).toHaveURL(/\/app\/list\/detail/);
}

const pages: ReadonlyArray<{ path: string; anchor: string }> = [
  { path: '/dashboard', anchor: '今日认证次数' },
  { path: '/account/user', anchor: '包含节点下全部账户' },
  { path: '/account/user-group', anchor: '新增用户组' },
  { path: '/account/identity-source', anchor: '身份源列表' },
  { path: '/authn/identity-provider', anchor: '提供商列表' },
  { path: '/authn/mfa', anchor: '多因素验证' },
  { path: '/security/setting?tab=authentication_policy', anchor: '用户范围' },
  { path: '/app/list', anchor: '添加应用' },
  { path: '/app/create', anchor: '标准协议' },
  { path: '/app/group', anchor: '创建分组' },
  { path: '/audit', anchor: '管理员行为' },
  { path: '/monitor/session', anchor: '会话 ID' },
  { path: '/security/setting', anchor: '用户并发数' },
  { path: '/security/password-policy', anchor: '密码长度限制' },
  { path: '/security/administrator', anchor: '系统管理员负责' },
  { path: '/setting/message', anchor: '邮件模板' },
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


  test('renders interface configuration defaults, presets and no reset button', async ({
    page
  }) => {
    const errors = watchConsole(page);

    await page.goto('/setting/system');
    await expect(page.locator('main')).toContainText('界面配置');
    await expect(page.getByPlaceholder('请输入系统名称')).not.toHaveValue('');
    await expect(page.getByPlaceholder('请输入登录页副标题')).toHaveValue(
      '一个身份，连接每一次访问'
    );
    await expect(page.getByPlaceholder('请输入页脚文案')).toHaveValue(
      '如遇登录问题，请联系系统管理员。'
    );
    await expect(page.getByPlaceholder('请输入版权信息')).toHaveValue(
      '© BrainID 保留所有权利'
    );
    await expect(page.getByText('全局主题色')).toBeVisible();
    await expect(page.getByRole('radio', { name: /品牌视频/ })).toBeChecked();
    await expect(page.getByRole('radio', { name: /暖橙/ })).toBeChecked();
    await expect(page.getByRole('button', { name: /重\s?置/ })).toHaveCount(0);
    await expect(
      page.locator('.ant-form-item-label').filter({ hasText: '主题模式' }).locator('.ant-form-item-required')
    ).toHaveCount(0);
    await page.waitForLoadState('networkidle');

    expectNoConsoleErrors(errors);
  });

  test('renders password policy user scope labels in the fine-grained editor', async ({
    page
  }) => {
    const errors = watchConsole(page);

    await page.goto('/security/password-policy');
    await page.getByRole('tab', { name: '细粒度策略' }).click();
    await page.getByRole('button', { name: /新建策略/ }).click();
    await expect(page.getByText('用户范围')).toBeVisible();
    await expect(page.getByText('所有用户', { exact: true })).toBeVisible();
    await expect(page.getByText('自定义', { exact: true })).toBeVisible();
    await expect(page.locator('body')).not.toContainText(
      'pages.setting.security.password_policy.'
    );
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
    await auditChromeButtons(page, { sidebar: true });
  });

  for (const { path } of pages) {
    test(`clicks every page button on ${path}`, async ({ page }, testInfo) => {
      await auditPageButtons(page, path, testInfo);
    });

    test(`clicks every action link on ${path}`, async ({ page }, testInfo) => {
      await auditActionLinks(page, path, testInfo);
    });
  }

  test('clicks every button and link on the current user detail page', async ({
    page
  }, testInfo) => {
    const response = await page.request.get(`${apiBasePath}/session/current_user`);
    const body = (await response.json()) as { result?: { accountId?: string } };
    const accountId = body.result?.accountId;
    expect(accountId).toBeTruthy();
    for (const type of ['user_info', 'login_audit']) {
      const detailPath = `/account/user/detail?type=${type}&id=${encodeURIComponent(accountId ?? '')}`;
      await auditPageButtons(page, detailPath, testInfo);
      await auditActionLinks(page, detailPath, testInfo);
    }
  });

  test('clicks every button and link on an app detail page', async ({ page }, testInfo) => {
    const manageLink = page.locator('main a:visible').filter({ hasText: /^管理$/ }).first();
    await page.goto('/app/list');
    await page.waitForLoadState('networkidle');
    if ((await manageLink.count()) === 0) {
      await createAppFromTemplate(page);
      await page.goto('/app/list');
    }
    await manageLink.click();
    await expect(page).toHaveURL(/\/app\/list\/detail/);
    const detailUrl = page.url();
    await auditPageButtons(page, detailUrl, testInfo);
    await auditActionLinks(page, detailUrl, testInfo);
    const appId = new URL(detailUrl).searchParams.get('id') ?? '';
    for (const type of ['protocol_config', 'access_policy']) {
      const detailPath = `/app/list/detail?type=${type}&id=${encodeURIComponent(appId)}`;
      await auditPageButtons(page, detailPath, testInfo);
      await auditActionLinks(page, detailPath, testInfo);
    }
  });
});
