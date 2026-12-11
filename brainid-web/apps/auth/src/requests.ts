import { apiBasePath, apiClient, axiosInstance } from '@brainid/api-client';
import type { CurrentStatusResult } from '@brainid/api-client';
import { createAuthService } from '@brainid/site-authentication';

export const authService = createAuthService({
  axios: axiosInstance,
  loginUrl: `${apiBasePath}/login`,
  logoutUrl: `${apiBasePath}/logout`,
  publicSecretUrl: `${apiBasePath}/public_secret`,
  currentUserUrl: `${apiBasePath}/session/current_user`
});

export async function fetchSessionStatus(): Promise<CurrentStatusResult | undefined> {
  const { data } = await apiClient.currentSessionStatus.portalCurrentSessionStatusGetCurrentStatus();
  return data.success ? data.result : undefined;
}

export function continueLogin(): void {
  window.location.replace(`${apiBasePath}/login/continue`);
}
