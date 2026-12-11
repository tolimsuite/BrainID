import { expect, test } from '@playwright/test';

import {
  ADMIN_PASSWORD,
  ADMIN_USERNAME,
  completePasswordReset,
  expectNoConsoleErrors,
  STORAGE_STATE,
  submitLogin,
  TARGET_PASSWORD,
  watchConsole
} from './helpers';

const portalUrl = process.env.BRAINID_E2E_PORTAL_URL ?? 'http://localhost:1989';

async function signIn(
  page: Parameters<typeof submitLogin>[0],
  label: string,
  currentPassword = ADMIN_PASSWORD
): Promise<string> {
  const loggedIn = await submitLogin(page, ADMIN_USERNAME, currentPassword);
  expect(loggedIn, `${label} sign-in failed for ${ADMIN_USERNAME}`).toBe(true);

  await page.waitForURL(
    (url) => url.pathname === '/dashboard' || url.pathname === '/reset-password',
    { timeout: 30_000 }
  );
  if (page.url().includes('/reset-password')) {
    await completePasswordReset(page, currentPassword, TARGET_PASSWORD);
    await page.waitForURL(/\/dashboard$/, { timeout: 30_000 });
    return TARGET_PASSWORD;
  }
  return currentPassword;
}

test('normalizes the administrator password and captures sessions', async ({ page }) => {
  const errors = watchConsole(page);

  await page.goto('/');
  const consolePassword = await signIn(page, 'console');
  await expect(page).toHaveURL(/\/dashboard$/);
  await page.context().storageState({ path: STORAGE_STATE.mgt });

  await page.goto(`${portalUrl}/`);
  await page.waitForURL((url) => url.pathname === '/account' || url.pathname === '/login', {
    timeout: 30_000
  });
  if (new URL(page.url()).pathname === '/login') {
    await signIn(page, 'portal', consolePassword);
  }
  await expect(page).toHaveURL(/\/account/, { timeout: 30_000 });
  await page.context().storageState({ path: STORAGE_STATE.portal });

  expectNoConsoleErrors(errors);
});
