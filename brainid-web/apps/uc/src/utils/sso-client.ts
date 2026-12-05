import { createBrainIdAxiosInstance } from '@brainid/api-client';
import { createSsoAuthenticationClient } from '@brainid/authentication';

const instance = createBrainIdAxiosInstance();

export const ssoClient = createSsoAuthenticationClient({
  axiosInstance: instance,
  storage: {
    read: () => null,
    write: () => undefined,
    clear: () => undefined
  }
});