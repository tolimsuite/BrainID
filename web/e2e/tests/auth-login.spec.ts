import { expect, test } from '@playwright/test';

import { expectNoConsoleErrors, watchConsole } from './helpers';

test.describe('auth login buttons', () => {
  test('clicks theme, language, and the empty login button safely', async ({ page }) => {
    test.setTimeout(120_000);
    const errors = watchConsole(page);
    await page.goto('/login');
    await expect(page.getByRole('button', { name: /登\s?录/ })).toBeVisible();
    await expect(page.getByRole('heading', { level: 1 })).toContainText('一个身份');

    await page.getByRole('button', { name: '切换主题', exact: true }).click();
    await expect(page.locator('[role="menuitem"]:visible').first()).toBeVisible();
    await page.keyboard.press('Escape');

    await page.getByRole('button', { name: '切换语言', exact: true }).click();
    await expect(page.getByRole('button', { name: 'Switch language', exact: true })).toBeVisible();
    await page.getByRole('button', { name: 'Switch language', exact: true }).click();
    await expect(page.getByRole('button', { name: '切换语言', exact: true })).toBeVisible();


    await page.getByRole('button', { name: /登\s?录/ }).click();
    await page.waitForTimeout(300);
    await expect(page).toHaveURL(/\/login/);
    expectNoConsoleErrors(errors);
  });

  test('switches login tabs and back', async ({ page }) => {
    const errors = watchConsole(page);
    await page.goto('/login');
    await page.getByRole('tab', { name: '验证码登录' }).click();
    await expect(page.getByRole('button', { name: /登\s?录/ })).toBeVisible();
    await page.getByRole('tab', { name: '账号密码登录' }).click();
    await expect(page.getByPlaceholder(/请输入用户名/)).toBeVisible();
    expectNoConsoleErrors(errors);
  });
});
