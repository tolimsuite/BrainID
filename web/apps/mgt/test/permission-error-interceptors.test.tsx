import { axiosInstance } from '@brainid/api-client';
import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, renderHook, waitFor } from '@testing-library/react';
import { App } from 'antd';
import type { ReactNode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';
import { useApiErrorFeedback } from '../src/hooks/use-api-error-feedback';
import { useUnauthorizedRedirect } from '../src/hooks/use-unauthorized-redirect';

const installHandlerMock = vi.hoisted(() => vi.fn());

vi.mock('@brainid/site-authentication', async (importOriginal) => {
  const actual =
    await importOriginal<typeof import('@brainid/site-authentication')>();
  return {
    ...actual,
    installUnauthorizedHandler: (axios: unknown, options: unknown) => {
      installHandlerMock(axios, options);
      return actual.installUnauthorizedHandler(
        axios as Parameters<typeof actual.installUnauthorizedHandler>[0],
        options as Parameters<typeof actual.installUnauthorizedHandler>[1]
      );
    }
  };
});

beforeEach(() => {
  installHandlerMock.mockClear();
});

afterEach(() => {
  cleanup();
});

describe('MGT API error interceptors', () => {
  it('reports 403 errors via toast without installing a 403 page redirect handler', async () => {
    const i18n = createI18n({
      defaultLocale: 'zh-CN',
      fallbackLocale: 'en-US',
      messages: { 'zh-CN': zhCN, 'en-US': enUS }
    });
    const wrapper = ({ children }: { children: ReactNode }) => (
      <I18nProvider i18n={i18n}>
        <App>{children}</App>
      </I18nProvider>
    );
    const { unmount } = renderHook(
      () => {
        useUnauthorizedRedirect();
        useApiErrorFeedback();
      },
      { wrapper }
    );

    try {
      expect(installHandlerMock).toHaveBeenCalledTimes(1);
      const options = installHandlerMock.mock.calls[0]?.[1] as {
        onForbidden?: unknown;
      };
      expect(options.onForbidden).toBeUndefined();

      await expect(
        axiosInstance.request({
          method: 'get',
          url: '/apis/brainid.tolim.cn/v1/custom_field/list',
          adapter: async (config) => {
            throw Object.assign(new Error('Request failed with status code 403'), {
              config,
              response: {
                status: 403,
                statusText: 'Forbidden',
                headers: {},
                data: { message: 'permission denied by role' },
                config
              }
            });
          }
        })
      ).rejects.toBeTruthy();

      await waitFor(() => {
        expect(document.body.textContent).toContain('permission denied by role');
      });
    } finally {
      unmount();
    }
  });
});
