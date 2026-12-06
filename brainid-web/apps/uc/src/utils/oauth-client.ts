import { createBrainIdAxiosInstance } from '@brainid/api-client';
import { createOAuthAuthenticationClient } from '@brainid/authentication';

const instance = createBrainIdAxiosInstance();

export const oauthClient = createOAuthAuthenticationClient({
  axiosInstance: instance,
  storage: {
    read: () => null,
    write: () => undefined,
    clear: () => undefined
  }
});