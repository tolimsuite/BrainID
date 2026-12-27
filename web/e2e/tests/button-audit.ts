import { expect, test } from '@playwright/test';
import type { Page, TestInfo } from '@playwright/test';

import { expectNoConsoleErrors, watchConsole } from './helpers';

type ButtonRow = { index: number; text: string; aria: string; title: string };

const CHROME_ARIA = new Set([
  '收起侧栏',
  '展开侧栏',
  'Collapse sidebar',
  'Expand sidebar',
  '切换主题',
  'Change theme',
  '切换语言',
  'Switch language',
  'Administrator'
]);

function label(row: ButtonRow): string {
  return row.aria || row.text || row.title || '(icon button)';
}

function isChrome(row: ButtonRow): boolean {
  return (
    CHROME_ARIA.has(row.aria) ||
    row.text === 'Administrator' ||
    row.text === 'AAdministrator' ||
    row.text === 'A'
  );
}

async function loadFresh(page: Page, path: string): Promise<void> {
  await page.goto(path);
  await expect(page.locator('body')).toBeVisible();

  await page.waitForLoadState('networkidle', { timeout: 5_000 }).catch(() => undefined);
}

async function closeDialogs(page: Page): Promise<string[]> {
  const titles: string[] = [];
  const dialogs = page.locator('[role="dialog"]:visible');
  for (let attempt = 0; attempt < 3 && (await dialogs.count()) > 0; attempt += 1) {
    const dialog = dialogs.first();
    const title =
      (await dialog
        .locator('.ant-modal-title')
        .first()
        .textContent({ timeout: 1_000 })
        .catch(() => '')) ?? '';
    if (title.trim()) titles.push(title.trim());
    const close = dialog.getByRole('button', { name: /^(关\s*闭|取\s*消|Close|Cancel)$/i }).first();
    if ((await close.count()) > 0) {
      await close.click({ timeout: 3_000 }).catch(() => undefined);
    } else {
      await page.keyboard.press('Escape');
    }
    await page.waitForTimeout(250);
  }
  if ((await dialogs.count()) > 0) {
    await page.keyboard.press('Escape');
    await page.waitForTimeout(200);
  }
  return titles;
}




export async function auditPageButtons(page: Page, path: string, testInfo: TestInfo): Promise<void> {
  test.setTimeout(240_000);
  const errors = watchConsole(page);
  const serverErrors: string[] = [];
  page.on('response', (response) => {
    if (response.status() >= 500) {
      serverErrors.push(
        `HTTP ${response.status()} ${response.request().method()} ${response.url()}`
      );
    }
  });

  await loadFresh(page, path);
  const rows: ButtonRow[] = await page
    .locator('button:visible:not([disabled])')
    .evaluateAll((elements) =>
      elements.map((element, index) => ({
        index,
        text: (element.textContent ?? '').trim().replace(/\s+/g, ' '),
        aria: element.getAttribute('aria-label') ?? '',
        title: element.getAttribute('title') ?? ''
      }))
    );
  const targets = rows.filter((row) => !isChrome(row));

  const evidence: Array<Record<string, unknown>> = [];
  for (const target of targets) {
    const name = label(target);
    await test.step(`clicks ${name} (#${target.index})`, async () => {
      await loadFresh(page, path);
      const buttons = page.locator('button:visible:not([disabled])');
      const button = buttons.nth(target.index);
      await expect(button).toHaveCount(1);
      const beforeUrl = page.url();
      await button.click({ timeout: 5_000 });
      await page.waitForTimeout(350);
      await page.waitForLoadState('networkidle', { timeout: 2_000 }).catch(() => undefined);
      const dialogTitles = await closeDialogs(page);
      if ((await page.locator('[role="dialog"]:visible').count()) > 0) {
        throw new Error(`dialog opened by ${name} could not be dismissed`);
      }
      if ((await page.locator('[role="menuitem"]:visible').count()) > 0) {
        await page.keyboard.press('Escape');
      }
      if (!page.url().includes('/login')) {
        await expect(page.locator('body')).not.toContainText('页面不存在');
      }
      evidence.push({
        index: target.index,
        label: name,
        text: target.text,
        aria: target.aria,
        dialogTitles,
        urlBefore: beforeUrl,
        urlAfter: page.url(),
        title: target.title
      });
      expectNoConsoleErrors(errors);
      expect(serverErrors).toEqual([]);
    });
  }

  await testInfo.attach(`button-clicks-${path.replace(/[^a-z0-9]+/gi, '-')}.json`, {
    body: JSON.stringify(evidence, null, 2),
    contentType: 'application/json'
  });
}



export async function auditChromeButtons(
  page: Page,
  options: { sidebar: boolean; path?: string }
): Promise<void> {
  test.setTimeout(120_000);
  const errors = watchConsole(page);
  const serverErrors: string[] = [];
  page.on('response', (response) => {
    if (response.status() >= 500) serverErrors.push(`HTTP ${response.status()} ${response.url()}`);
  });
  await loadFresh(page, options.path ?? '/dashboard');

  if (options.sidebar) {
    await page.getByRole('button', { name: '收起侧栏', exact: true }).click();
    await expect(page.getByRole('button', { name: '展开侧栏', exact: true })).toBeVisible();
    await page.getByRole('button', { name: '展开侧栏', exact: true }).click();
    await expect(page.getByRole('button', { name: '收起侧栏', exact: true })).toBeVisible();
  }
  await page.getByRole('button', { name: '切换主题', exact: true }).click();
  await expect(page.locator('[role="menuitem"]:visible').first()).toBeVisible();
  await page.keyboard.press('Escape');
  await page.getByRole('button', { name: '切换语言', exact: true }).click();
  await expect(page.getByRole('button', { name: 'Change theme', exact: true })).toBeVisible();
  await page.getByRole('button', { name: 'Switch language', exact: true }).click();
  await expect(page.getByRole('button', { name: '切换主题', exact: true })).toBeVisible();
  await page.getByRole('button', { name: 'Administrator', exact: true }).click();
  await expect(page.locator('[role="menuitem"]:visible').last()).toBeVisible();
  await page.keyboard.press('Escape');

  expectNoConsoleErrors(errors);
  expect(serverErrors).toEqual([]);
}



export async function auditActionLinks(page: Page, path: string, testInfo: TestInfo): Promise<void> {
  test.setTimeout(240_000);
  const errors = watchConsole(page);
  const serverErrors: string[] = [];
  page.on('response', (response) => {
    if (response.status() >= 500) {
      serverErrors.push(`HTTP ${response.status()} ${response.request().method()} ${response.url()}`);
    }
  });

  await loadFresh(page, path);
  const rows: ButtonRow[] = await page
    .locator('main a:visible:not([aria-disabled="true"])')
    .evaluateAll((elements) =>
      elements.map((element, index) => ({
        index,
        text: (element.textContent ?? '').trim().replace(/\s+/g, ' '),
        aria: element.getAttribute('aria-label') ?? '',
        title: element.getAttribute('title') ?? ''
      }))
    );
  const evidence: Array<Record<string, unknown>> = [];
  for (const target of rows) {
    const name = label(target);
    await test.step(`clicks link ${name} (#${target.index})`, async () => {
      await loadFresh(page, path);
      const links = page.locator('main a:visible:not([aria-disabled="true"])');
      const link = links.nth(target.index);
      await expect(link).toHaveCount(1);
      const beforeUrl = page.url();
      await link.click({ timeout: 5_000 });
      await page.waitForTimeout(350);
      await page.waitForLoadState('networkidle', { timeout: 2_000 }).catch(() => undefined);
      const dialogTitles = await closeDialogs(page);
      if ((await page.locator('[role="dialog"]:visible').count()) > 0) {
        throw new Error(`dialog opened by link ${name} could not be dismissed`);
      }
      const popoverCancel = page
        .locator('.ant-popconfirm:visible button, .ant-popover:visible button')
        .filter({ hasText: /^(取\s*消|Cancel)$/ } )
        .first();
      if ((await popoverCancel.count()) > 0) {
        await popoverCancel.click({ timeout: 3_000 }).catch(() => undefined);
      } else if ((await page.locator('.ant-popconfirm:visible, .ant-popover:visible').count()) > 0) {
        await page.keyboard.press('Escape');
      }
      if ((await page.locator('[role="menu"]:visible, [role="menuitem"]:visible').count()) > 0) {
        await page.keyboard.press('Escape');
      }
      evidence.push({
        index: target.index,
        label: name,
        text: target.text,
        aria: target.aria,
        dialogTitles,
        urlBefore: beforeUrl,
        urlAfter: page.url()
      });
      expectNoConsoleErrors(errors);
      expect(serverErrors).toEqual([]);
    });
  }

  await testInfo.attach(`action-link-clicks-${path.replace(/[^a-z0-9]+/gi, '-')}.json`, {
    body: JSON.stringify(evidence, null, 2),
    contentType: 'application/json'
  });
}
