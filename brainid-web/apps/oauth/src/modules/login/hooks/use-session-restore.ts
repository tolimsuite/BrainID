import { useEffect, useRef, useState } from 'react';

import { useNavigate } from '@tanstack/react-router';

import { toast } from '@brainid/share-ui';

import { useSession } from '../../../context/session';
import { useFinishLogin } from '../../../hooks/use-finish-login';
import { i18n } from '../../../i18n';
import { authClient } from '../../../utils/client';
import { describeError } from '../../../utils/errors';
import { hasLoginRedirect } from '../../../utils/redirect';

type UseSessionRestoreOptions = {
  searchStr: string;
  blocked: boolean;
  stepUpToken: string | undefined;
  stepUpTwoFactor: string | undefined;
};

export function useSessionRestore({
  searchStr,
  blocked,
  stepUpToken,
  stepUpTwoFactor
}: UseSessionRestoreOptions) {
  const navigate = useNavigate();
  const { session, pendingMfa, setPendingMfa } = useSession();
  const finishLogin = useFinishLogin();
  const finishLoginRef = useRef(finishLogin);
  finishLoginRef.current = finishLogin;
  const [rememberNonce, setRememberNonce] = useState(0);

  useEffect(() => {
    if (!stepUpToken || session || pendingMfa) {
      return;
    }
    const twoFactor = Number(stepUpTwoFactor);
    if (!Number.isInteger(twoFactor) || twoFactor <= 0) {
      return;
    }
    setPendingMfa({ token: stepUpToken, twoFactor, rememberMe: false });
    void navigate({ to: '/login/mfa', search: true, replace: true });
  }, [navigate, pendingMfa, session, setPendingMfa, stepUpToken, stepUpTwoFactor]);

  useEffect(() => {
    if (session || pendingMfa || blocked) {
      return;
    }
    let cancelled = false;
    const restoreRemembered = () => {
      if (!hasLoginRedirect(searchStr)) {
        return;
      }
      void authClient
        .rememberMe()
        .then((restored) => {
          if (!cancelled && restored) {
            finishLoginRef.current(restored);
          }
        })
        .catch((rememberError) => {
          if (cancelled) {
            return;
          }
          toast.error(describeError(rememberError, i18n.t('login.rememberFailed')), {
            id: 'login-remember',
            duration: 8000,
            action: {
              label: i18n.t('common.retry'),
              onClick: () => {
                toast.dismiss('login-remember');
                setRememberNonce((value) => value + 1);
              }
            }
          });
        });
    };
    void authClient
      .currentSession()
      .then((existing) => {
        if (cancelled) {
          return;
        }
        if (existing) {
          if ((existing.twoFactor ?? 0) > 0) {
            setPendingMfa({
              token: existing.accessToken,
              twoFactor: existing.twoFactor ?? 0,
              rememberMe: false
            });
            void navigate({ to: '/login/mfa', search: true, replace: true });
            return;
          }
          finishLoginRef.current(existing);
          return;
        }
        restoreRemembered();
      })
      .catch(() => {
        if (!cancelled) {
          restoreRemembered();
        }
      });
    return () => {
      cancelled = true;
    };
  }, [blocked, navigate, pendingMfa, rememberNonce, searchStr, session, setPendingMfa]);

  useEffect(() => {
    if (pendingMfa && !session) {
      void navigate({ to: '/login/mfa', search: true, replace: true });
    }
  }, [navigate, pendingMfa, session]);
}
