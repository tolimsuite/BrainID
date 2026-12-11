import path from 'node:path';
import { fileURLToPath } from 'node:url';

import { defineConfig, devices } from '@playwright/test';

const mgtUrl = process.env.BRAINID_E2E_MGT_URL ?? 'http://localhost:1898';
const portalUrl = process.env.BRAINID_E2E_PORTAL_URL ?? 'http://localhost:1989';
const configDir = path.dirname(fileURLToPath(import.meta.url));
const storageState = (name: string): string => path.join(configDir, 'tests/.auth', name);

export default defineConfig({
  testDir: './tests',
  outputDir: './test-results',
  timeout: 60_000,
  fullyParallel: false,
  forbidOnly: Boolean(process.env.CI),
  retries: process.env.CI ? 1 : 0,
  reporter: process.env.CI ? [['list'], ['html', { open: 'never' }]] : 'list',
  use: {
    locale: 'zh-CN',
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure'
  },
  projects: [
    {
      name: 'setup',
      testMatch: /setup\.spec\.ts/,
      use: { ...devices['Desktop Chrome'], baseURL: mgtUrl }
    },
    {
      name: 'mgt',
      testMatch: /mgt\.spec\.ts/,
      dependencies: ['setup'],
      use: {
        ...devices['Desktop Chrome'],
        baseURL: mgtUrl,
        storageState: storageState('mgt.json')
      }
    },
    {
      name: 'portal',
      testMatch: /portal\.spec\.ts/,
      dependencies: ['setup'],
      use: {
        ...devices['Desktop Chrome'],
        baseURL: portalUrl,
        storageState: storageState('portal.json')
      }
    },
    {
      name: 'api',
      testMatch: /api\.spec\.ts/,
      use: { baseURL: portalUrl }
    }
  ]
});
