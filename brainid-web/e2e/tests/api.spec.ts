import { expect, test } from '@playwright/test';

import { apiBasePath } from '@brainid/api-client';

const api = apiBasePath;

test('rejects a public-secret request without a type', async ({ request }) => {
  const response = await request.get(`${api}/public_secret`);
  expect(response.status()).toBe(400);
});

test('issues a login secret for the login type', async ({ request }) => {
  const response = await request.get(`${api}/public_secret?type=login`);
  expect(response.status()).toBe(200);
  const body = (await response.json()) as { success?: boolean; result?: { secret?: string } };
  expect(body.success).toBe(true);
  expect(body.result?.secret).toBeTruthy();
});

test('rejects anonymous access to the current user', async ({ request }) => {
  const response = await request.get(`${api}/session/current_user`);
  expect(response.status()).toBe(401);
});
