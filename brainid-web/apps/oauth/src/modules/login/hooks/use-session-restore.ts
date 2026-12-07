import { useEffect, useRef, useState } from 'react';

import { useNavigate } from '@tanstack/react-router';

import type { BrainIdSession } from '@brainid/authentication';
import { toast } from '@brainid/share-ui';

import { useSession } from '../../../context/session';
import { i18n } from '../../../i18n';
import { authClient } from '../../../utils/client';
import { describeError } from '../../../utils/errors';
import { hasLoginRedirect } from '../../../utils/redirect';

type UseSessionRestoreOptions = {
  searchStr: string;
  blocked: boolean;
  stepUpToken: string | undefined;
  stepUpTwoFactor: string | undefined;
  onSession: (session: BrainIdSession) => void;
};

export function useSessionRestore({
  searchStr,
  blocked,
  stepUpToken,
  stepUpTwoFactor,
  onSession
}: UseSessionRestoreOptions) {
  const navigate = useNavigate();
  const { session, pendingMfa, setPendingMfa } = useSession();
  const onSessionRef = useRef(onSession);
  onSessionRef.current = onSession;
  const [rememberNonce, setRememberNonce] = useState(0);
  const [checking, setChecking] = useState(true);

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
    if (session || pendingMfa) {
      return;
    }
    if (blocked) {
      setChecking(false);
      return;
    }
    let cancelled = false;
    setChecking(true);
    const stopChecking = () => {
      if (!cancelled) {
        setChecking(false);
      }
    };
    const restoreRemembered = () => {
      if (!hasLoginRedirect(searchStr)) {
        stopChecking();
        return;
      }
      void authClient
        .rememberMe()
        .then((restored) => {
          if (cancelled) {
            return;
          }
          if (restored) {
            onSessionRef.current(restored);
            return;
          }
          stopChecking();
        })
        .catch((rememberError) => {
          if (cancelled) {
            return;
          }
          stopChecking();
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
          onSessionRef.current(existing);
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

  return { checking };
}
