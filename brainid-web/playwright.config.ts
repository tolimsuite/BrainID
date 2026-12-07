import { defineConfig, devices } from '@playwright/test';

const reuseExistingServer = !process.env.CI;
const mockApiPort = process.env.MOCK_PORT ?? '9000';

export default defineConfig({
  testDir: './e2e',
  fullyParallel: false,
  forbidOnly: Boolean(process.env.CI),
  retries: process.env.CI ? 2 : 0,
  workers: process.env.CI ? 1 : undefined,
  reporter: [['list'], ['html', { open: 'never' }]],
  use: {
    baseURL: process.env.E2E_BASE_URL ?? 'http://localhost:4200',
    trace: 'on-first-retry',
    screenshot: 'only-on-failure',
    video: 'retain-on-failure'
  },
  webServer: [
    {
      command: 'npm run mock:api',
      url: `http://localhost:${mockApiPort}`,
      reuseExistingServer,
      timeout: 120000
    },
    {
      command: 'npm run dev --workspace @brainid/oauth',
      url: 'http://localhost:4200',
      reuseExistingServer,
      timeout: 240000
    },
    {
      command: 'npm run dev --workspace @brainid/mgpt',
      url: 'http://localhost:4201',
      reuseExistingServer,
      timeout: 240000
    },
    {
      command: 'npm run dev --workspace @brainid/uc',
      url: 'http://localhost:4202',
      reuseExistingServer,
      timeout: 240000
    }
  ],
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }]
});
