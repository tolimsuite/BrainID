import axios, { AxiosError, type AxiosAdapter } from 'axios';
import { describe, expect, it, vi } from 'vitest';

import { installUnauthorizedHandler } from '../src/unauthorized';

function adapterWithStatus(status: number): AxiosAdapter {
  return async (config) => {
    const response = { data: null, status, statusText: String(status), headers: {}, config };
    if (status >= 400) {
      throw new AxiosError(
        `Request failed with status code ${status}`,
        String(status),
        config,
        null,
        response
      );
    }
    return response;
  };
}

describe('installUnauthorizedHandler', () => {
  it('notifies on 401 responses', async () => {
    const axiosInstance = axios.create({ adapter: adapterWithStatus(401) });
    const onUnauthorized = vi.fn();
    installUnauthorizedHandler(axiosInstance, { onUnauthorized });

    await expect(
      axiosInstance.get('/apis/brainid.tolim.cn/0.1.0-alpha.1/session/current_user')
    ).rejects.toThrow();

    expect(onUnauthorized).toHaveBeenCalledTimes(1);
    expect(onUnauthorized.mock.calls[0]?.[0].response.status).toBe(401);
  });

  it('ignores 401 responses from the login and secret endpoints by default', async () => {
    const axiosInstance = axios.create({ adapter: adapterWithStatus(401) });
    const onUnauthorized = vi.fn();
    installUnauthorizedHandler(axiosInstance, { onUnauthorized });

    await expect(
      axiosInstance.post('/apis/brainid.tolim.cn/0.1.0-alpha.1/login')
    ).rejects.toThrow();
    await expect(
      axiosInstance.get('/apis/brainid.tolim.cn/0.1.0-alpha.1/public_secret')
    ).rejects.toThrow();

    expect(onUnauthorized).not.toHaveBeenCalled();
  });

  it('ignores non-401 failures', async () => {
    const axiosInstance = axios.create({ adapter: adapterWithStatus(500) });
    const onUnauthorized = vi.fn();
    installUnauthorizedHandler(axiosInstance, { onUnauthorized });

    await expect(
      axiosInstance.get('/apis/brainid.tolim.cn/0.1.0-alpha.1/user/list')
    ).rejects.toThrow();

    expect(onUnauthorized).not.toHaveBeenCalled();
  });

  it('supports custom ignored urls', async () => {
    const axiosInstance = axios.create({ adapter: adapterWithStatus(401) });
    const onUnauthorized = vi.fn();
    installUnauthorizedHandler(axiosInstance, {
      onUnauthorized,
      isIgnoredUrl: (url) => url?.includes('/session/current_user') ?? false
    });

    await expect(
      axiosInstance.get('/apis/brainid.tolim.cn/0.1.0-alpha.1/session/current_user')
    ).rejects.toThrow();
    expect(onUnauthorized).not.toHaveBeenCalled();
  });

  it('stops handling after the returned disposer runs', async () => {
    const axiosInstance = axios.create({ adapter: adapterWithStatus(401) });
    const onUnauthorized = vi.fn();
    const dispose = installUnauthorizedHandler(axiosInstance, { onUnauthorized });

    dispose();
    await expect(
      axiosInstance.get('/apis/brainid.tolim.cn/0.1.0-alpha.1/user/list')
    ).rejects.toThrow();

    expect(onUnauthorized).not.toHaveBeenCalled();
  });
});
