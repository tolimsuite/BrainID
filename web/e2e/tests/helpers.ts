import path from 'node:path';
import { fileURLToPath } from 'node:url';

import { expect } from '@playwright/test';
import type { Page } from '@playwright/test';
import { apiBasePath } from '@brainid/api-client';

export const ADMIN_USERNAME = process.env.BRAINID_E2E_ADMIN_USERNAME ?? 'parsonbyte';
export const ADMIN_PASSWORD = process.env.BRAINID_E2E_ADMIN_PASSWORD ?? 'brainid.cn';
export const TARGET_PASSWORD = process.env.BRAINID_E2E_TARGET_PASSWORD ?? 'Brainid@2026';

const testsDir = path.dirname(fileURLToPath(import.meta.url));

export const STORAGE_STATE = {
  mgt: path.join(testsDir, '.auth/mgt.json'),
  uc: path.join(testsDir, '.auth/uc.json')
};

const IGNORED_CONSOLE_ERRORS = [
  /^Warning:/,
  /^Blocked script execution in 'about:srcdoc' because the document's frame is sandboxed/
];
const UNAUTHORIZED_CONSOLE_ERROR =
  /Failed to load resource: the server responded with a status of 401/;
const ALLOWED_UNAUTHORIZED_PATHS = new Set([`${apiBasePath}/session/current_user`]);

function isAllowedUnauthorizedUrl(url: string): boolean {
  try {
    return ALLOWED_UNAUTHORIZED_PATHS.has(new URL(url).pathname);
  } catch {
    return false;
  }
}

export function watchConsole(page: Page): string[] {
  const errors: string[] = [];
  page.on('console', (message) => {
    if (message.type() !== 'error') {
      return;
    }
    const text = message.text();
    if (IGNORED_CONSOLE_ERRORS.some((pattern) => pattern.test(text))) {
      return;
    }
    if (
      UNAUTHORIZED_CONSOLE_ERROR.test(text) &&
      isAllowedUnauthorizedUrl(message.location().url)
    ) {
      return;
    }
    errors.push(text);
  });
  page.on('response', (response) => {
    if (
      response.status() === 401 &&
      !isAllowedUnauthorizedUrl(response.url())
    ) {
      errors.push(`Unexpected 401 response: ${response.url()}`);
    }
  });
  page.on('pageerror', (error) => {
    errors.push(error.message);
  });
  return errors;
}

export function expectNoConsoleErrors(errors: string[]): void {
  expect(errors).toEqual([]);
}

export function passwordField(
  page: Page,
  name: 'oldPassword' | 'newPassword' | 'confirmPassword'
): ReturnType<Page['locator']> {
  return page.locator(`input[id="${name}"], input[id$="_${name}"]`);
}

export async function submitLogin(
  page: Page,
  username: string,
  password: string
): Promise<boolean> {
  await expect(page.getByPlaceholder(/请输入用户名/)).toBeVisible({ timeout: 15_000 });
  await page.getByPlaceholder(/请输入用户名/).fill(username);
  await page.getByPlaceholder(/请输入登录密码/).fill(password);
  const existingNotices = await page.locator('.ant-message-notice').count();
  await page.getByRole('button', { name: /登\s?录/ }).click();
  const notice = page.locator('.ant-message-notice').nth(existingNotices);
  try {
    await Promise.race([
      page
        .getByPlaceholder(/请输入用户名/)
        .waitFor({ state: 'detached', timeout: 15_000 }),
      notice.waitFor({ state: 'visible', timeout: 15_000 })
    ]);
  } catch {
    return false;
  }
  if (await notice.isVisible().catch(() => false)) {
    return false;
  }
  await page
    .waitForURL((url) => url.pathname !== '/login', { timeout: 15_000 })
    .catch(() => undefined);
  return !new URL(page.url()).pathname.startsWith('/login');
}

export async function completePasswordReset(
  page: Page,
  currentPassword: string,
  newPassword: string
): Promise<void> {
  await expect(page).toHaveURL(/\/reset-password/);
  await passwordField(page, 'oldPassword').fill(currentPassword);
  await passwordField(page, 'newPassword').fill(newPassword);
  await passwordField(page, 'confirmPassword').fill(newPassword);
  await page.getByRole('button', { name: '确认修改' }).click();
  await page.waitForURL((url) => !url.pathname.startsWith('/reset-password'), {
    timeout: 30_000
  });
}
