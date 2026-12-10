import { apiBasePath, axiosInstance } from '@brainid/api-client';
import { createAuthService } from '@brainid/site-authentication';

export const authService = createAuthService({
  axios: axiosInstance,
  loginUrl: `${apiBasePath}/login`,
  logoutUrl: `${apiBasePath}/logout`,
  publicSecretUrl: `${apiBasePath}/public_secret`,
  currentUserUrl: `${apiBasePath}/session/current_user`
});
