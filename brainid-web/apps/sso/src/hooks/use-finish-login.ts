import { useCallback } from 'react';

import { useNavigate, useRouterState } from '@tanstack/react-router';

import type { BrainIdSession } from '@brainid/authentication';

import { useSession } from '../context/session';
import { i18n } from '../i18n';
import { allowedRedirectOrigins, hasLoginRedirect, loginRedirectTarget } from '../utils/redirect';

export function useFinishLogin() {
  const { setSession } = useSession();
  const search = useRouterState({ select: (state) => state.location.searchStr });
  const navigate = useNavigate();

  return useCallback(
    (session: BrainIdSession) => {
      setSession(session);
      if (hasLoginRedirect(search)) {
        window.location.assign(
          loginRedirectTarget(search, '/login', window.location.origin, allowedRedirectOrigins())
        );
        return;
      }
      navigate({
        to: '/error',
        search: { code: '400', message: i18n.t('login.missingRedirect') },
        replace: true
      });
    },
    [navigate, search, setSession]
  );
}
