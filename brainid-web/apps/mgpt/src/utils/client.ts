import type { BrainIdSession } from '@brainid/authentication';
import { createManagementAuthenticationClient } from '@brainid/authentication';
import { createBrainIdAxiosInstance } from '@brainid/api-client';
import { createJsonStorage } from '@brainid/share-utils';

import { isAuthEndpoint } from './auth-endpoint';
import { MGPT_SESSION_KEY } from './session-storage';

const sessionStorageJson = createJsonStorage(sessionStorage);

const REFRESH_SKEW_MS = 30_000;

interface RetriedRequestConfig {
  url?: string;
  _retry?: boolean;
}

type AxiosRequestConfig = Parameters<ReturnType<typeof createBrainIdAxiosInstance>['request']>[0];

let redirectingToLogin = false;

const instance = createBrainIdAxiosInstance();

export const authClient = createManagementAuthenticationClient({
  axiosInstance: instance,
  storage: {
    read: () => sessionStorageJson.get<BrainIdSession>(MGPT_SESSION_KEY),
    write: (session) => sessionStorageJson.set(MGPT_SESSION_KEY, session),
    clear: () => sessionStorageJson.remove(MGPT_SESSION_KEY)
  }
});

function redirectToLogin(): void {
  if (redirectingToLogin) {
    return;
  }
  redirectingToLogin = true;
  authClient.clear();
  const current = `${window.location.pathname}${window.location.search}`;
  const target = current.startsWith('/login')
    ? '/login'
    : `/login?redirect=${encodeURIComponent(current)}`;
  window.location.assign(target);
}

instance.interceptors.request.use(async (config) => {
  if (isAuthEndpoint(config.url) || !authClient.session()) {
    return config;
  }
  if (!authClient.isExpired(REFRESH_SKEW_MS)) {
    return config;
  }
  try {
    await authClient.refresh();
    return config;
  } catch (error) {
    redirectToLogin();
    return Promise.reject(error);
  }
});

instance.interceptors.response.use(
  (response) => response,
  async (error: unknown) => {
    const requestError = error as {
      config?: RetriedRequestConfig;
      response?: { status?: number };
    };
    const config = requestError.config;
    if (
      requestError.response?.status !== 401 ||
      !config ||
      config._retry ||
      isAuthEndpoint(config.url)
    ) {
      return Promise.reject(error);
    }
    config._retry = true;
    if (!authClient.session()) {
      redirectToLogin();
      return Promise.reject(error);
    }
    try {
      await authClient.refresh();
    } catch {
      redirectToLogin();
      return Promise.reject(error);
    }
    try {
      return await instance.request(config as AxiosRequestConfig);
    } catch (replayError) {
      if ((replayError as { response?: { status?: number } }).response?.status === 401) {
        redirectToLogin();
      }
      return Promise.reject(replayError);
    }
  }
);
