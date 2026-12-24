import { apiBasePath } from '@brainid/api-client';
import { expect, test } from '@playwright/test';
import type { Page } from '@playwright/test';

import { watchConsole } from './helpers';

const ALLOWED_PATH = `${apiBasePath}/session/current_user`;
const REJECTED_PATH = `${apiBasePath}/account/user`;

async function setupUnauthorizedProbe(page: Page, unauthorizedPath: string): Promise<void> {
  await page.route('**/*', async (route) => {
    const pathname = new URL(route.request().url()).pathname;
    if (pathname === unauthorizedPath) {
      await route.fulfill({ status: 401, contentType: 'application/json', body: '{}' });
      return;
    }
    await route.fulfill({
      status: 200,
      contentType: 'text/html',
      body: '<!doctype html><title>unauthorized probe</title>'
    });
  });
}

test('allows the startup current-user 401 only', async ({ page }) => {
  await setupUnauthorizedProbe(page, ALLOWED_PATH);
  const errors = watchConsole(page);
  await page.goto('http://brainid-e2e.invalid/');
  const consoleMessage = page.waitForEvent('console', (message) =>
    message.text().includes('status of 401')
  );
  const status = await page.evaluate(async (path) => (await fetch(path)).status, ALLOWED_PATH);

  expect(status).toBe(401);
  expect((await consoleMessage).text()).toContain('401');
  expect(errors).toEqual([]);
});

test('reports an unauthorized 401 from another resource', async ({ page }) => {
  await setupUnauthorizedProbe(page, REJECTED_PATH);
  const errors = watchConsole(page);
  await page.goto('http://brainid-e2e.invalid/');
  const consoleMessage = page.waitForEvent('console', (message) =>
    message.text().includes('status of 401')
  );
  const status = await page.evaluate(async (path) => (await fetch(path)).status, REJECTED_PATH);

  expect(status).toBe(401);
  await consoleMessage;
  expect(errors).toContain(`Unexpected 401 response: http://brainid-e2e.invalid${REJECTED_PATH}`);
  expect(errors.some((error) => error.includes('Failed to load resource'))).toBe(true);
});
