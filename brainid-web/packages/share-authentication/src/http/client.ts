import { createBrainIdAxiosInstance } from "@brainid/api-client";
import type { AxiosInstance } from "axios";

import type { SessionStore } from "../core/session-store";
import type { AuthenticationClientOptions } from "../core/types";

export function createAuthenticationHttpClient(
  options: AuthenticationClientOptions,
  store: SessionStore
): AxiosInstance {
  if (options.axiosInstance) {
    options.axiosInstance.interceptors.request.use((config) => {
      const token = store.tokenValue;
      if (token) {
        config.headers.set("brainid-sso", token);
      }
      return config;
    });
    return options.axiosInstance;
  }
  return createBrainIdAxiosInstance({
    baseUrl: options.baseUrl,
    withCredentials: options.withCredentials,
    getSessionToken: () => store.tokenValue
  });
}