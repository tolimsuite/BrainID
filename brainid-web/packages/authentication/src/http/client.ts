import { createBrainIdAxiosInstance } from '@brainid/api-client';
import type { AxiosInstance } from 'axios';

import type { TokenStore } from '../core/token-store';
import type { AuthenticationClientOptions } from '../core/types';

export function createAuthenticationHttpClient(
  options: AuthenticationClientOptions,
  store: TokenStore
): AxiosInstance {
  if (options.axiosInstance) {
    options.axiosInstance.interceptors.request.use((config) => {
      const token = store.accessToken;
      if (token) {
        config.headers.set('Authorization', `Bearer ${token}`);
      }
      return config;
    });
    return options.axiosInstance;
  }
  return createBrainIdAxiosInstance({
    baseUrl: options.baseUrl,
    withCredentials: options.withCredentials,
    getAccessToken: () => store.accessToken
  });
}
