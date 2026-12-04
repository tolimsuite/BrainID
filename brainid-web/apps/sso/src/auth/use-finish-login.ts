import { useCallback } from 'react';

import { useRouterState } from '@tanstack/react-router';

import type { BrainIdSession } from '@brainid/authentication';

import { allowedRedirectOrigins, hasLoginRedirect, loginRedirectTarget } from '../lib/redirect';
import { useSession } from './session';

export function useFinishLogin() {
  const { setSession } = useSession();
  const search = useRouterState({ select: (state) => state.location.searchStr });

  return useCallback(
    (session: BrainIdSession) => {
      setSession(session);
      if (!hasLoginRedirect(search)) {
        return false;
      }
      window.location.assign(
        loginRedirectTarget(search, '/login', window.location.origin, allowedRedirectOrigins())
      );
      return true;
    },
    [search, setSession]
  );
}
