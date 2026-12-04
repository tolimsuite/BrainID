import { useCallback } from 'react';

import { useRouterState } from '@tanstack/react-router';

import type { BrainIdSession } from '@brainid/authentication';

import { useSession } from '../context/session';
import { allowedRedirectOrigins, hasLoginRedirect, loginRedirectTarget } from '../utils/redirect';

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
