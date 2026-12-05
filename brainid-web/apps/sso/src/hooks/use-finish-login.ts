import { useCallback } from 'react';

import { useNavigate, useRouterState } from '@tanstack/react-router';

import type { BrainIdSession } from '@brainid/authentication';

import { useSession } from '../context/session';
import { i18n } from '../i18n';
import { errorStatus } from '../utils/errors';
import { redirectWithCongress } from '../utils/handoff';
import { buildPortalCallbackUrl } from '../utils/portal';
import {
  allowedRedirectOrigins,
  resolveCongressAudience,
  resolveLoginRedirect
} from '../utils/redirect';

let lastAssignedTarget: string | null = null;

function beginRedirect(target: string): boolean {
  if (target === window.location.href || target === lastAssignedTarget) {
    return false;
  }
  lastAssignedTarget = target;
  return true;
}

export function useFinishLogin() {
  const { setSession } = useSession();
  const search = useRouterState({ select: (state) => state.location.searchStr });
  const navigate = useNavigate();

  return useCallback(
    async (session: BrainIdSession, searchOverride?: string) => {
      const effectiveSearch = searchOverride ?? search;
      setSession(session);
      const resolution = resolveLoginRedirect(
        effectiveSearch,
        window.location.origin,
        allowedRedirectOrigins()
      );

      if (resolution.status === 'untrusted') {
        navigate({
          to: '/error',
          search: {
            code: '400',
            message: i18n.t('login.untrustedRedirect'),
            reason: 'untrustedRedirect'
          },
          replace: true
        });
        return;
      }

      const target = resolution.status === 'ok' ? resolution.target : buildPortalCallbackUrl();
      const audience = resolveCongressAudience(effectiveSearch, resolution.status !== 'missing');
      const handoff =
        resolution.status === 'missing' ||
        new URLSearchParams(effectiveSearch).get('handoff') === 'congress';

      if (!handoff) {
        if (!beginRedirect(target)) {
          navigate({
            to: '/error',
            search: { code: '400' },
            replace: true
          });
          return;
        }
        window.location.assign(target);
        return;
      }
      if (!beginRedirect(target)) {
        navigate({
          to: '/error',
          search: { code: '400' },
          replace: true
        });
        return;
      }
      try {
        await redirectWithCongress(target, audience);
      } catch (error) {
        lastAssignedTarget = null;
        navigate({
          to: '/login/handoff',
          search: {
            target,
            reason: errorStatus(error) === 403 ? 'forbidden' : 'failed',
            audience
          },
          replace: true
        });
      }
    },
    [navigate, search, setSession]
  );
}
