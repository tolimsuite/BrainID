import { useCallback } from 'react';

import { useNavigate, useRouterState } from '@tanstack/react-router';

import type { BrainIdSession } from '@brainid/authentication';
import { toast } from '@brainid/share-ui';

import { useSession } from '../context/session';
import { i18n } from '../i18n';
import { authClient } from '../utils/client';
import { describeError } from '../utils/errors';
import { allowedRedirectOrigins, hasLoginRedirect, loginRedirectTarget } from '../utils/redirect';

export function useFinishLogin() {
  const { setSession } = useSession();
  const search = useRouterState({ select: (state) => state.location.searchStr });
  const navigate = useNavigate();

  return useCallback(
    async (session: BrainIdSession, searchOverride?: string) => {
      const effectiveSearch = searchOverride ?? search;
      setSession(session);
      if (hasLoginRedirect(effectiveSearch)) {
        let target = loginRedirectTarget(
          effectiveSearch,
          '/login',
          window.location.origin,
          allowedRedirectOrigins()
        );
        if (new URLSearchParams(effectiveSearch).get('handoff') === 'congress') {
          try {
            const congress = await authClient.createCongress();
            const redirect = new URL(target);
            redirect.searchParams.set('congress', congress);
            target = redirect.toString();
          } catch (error) {
            toast.error(describeError(error, i18n.t('login.handoffFailed')), {
              id: 'login-handoff',
              duration: 8000
            });
            return;
          }
        }
        window.location.assign(target);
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
