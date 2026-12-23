import type { CurrentUserResult } from '@brainid/api-client';

import { useAuth } from './provider';

export function useCurrentUser(): CurrentUserResult | undefined {
  return useAuth().currentUser;
}

export function useIsAuthenticated(): boolean {
  return useAuth().isAuthenticated;
}
