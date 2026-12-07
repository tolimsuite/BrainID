import { useEffect, useRef, useState } from 'react';

import { useNavigate } from '@tanstack/react-router';

import { toast } from '@brainid/share-ui';

import { useSession } from '../../../../store/session';
import { i18n, useI18n } from '../../../../i18n';
import { authClient } from '../../../../utils/client';
import { describeError } from '../../../../utils/errors';
import { buildOAuthLogoutUrl } from '../../../../utils/oauth';

export type LoginCallbackController = {
  failed: boolean;
  reason: string;
  retry: () => void;
  logout: () => void;
};

export function useLoginCallback(congress: string): LoginCallbackController {
  const { t } = useI18n();
  const { setSession } = useSession();
  const navigate = useNavigate();
  const started = useRef(false);
  const [failed, setFailed] = useState(false);
  const [reason, setReason] = useState('');

  useEffect(() => {
    if (started.current) {
      return;
    }
    started.current = true;

    if (!congress) {
      const existing = authClient.session();
      if (existing && existing.expiresAt > Date.now()) {
        setSession(existing);
        void navigate({ to: '/', replace: true });
        return;
      }
      setFailed(true);
      setReason(t('login.callbackMissing'));
      toast.error(i18n.t('login.callbackMissing'), { id: 'login-callback' });
      return;
    }

    void (async () => {
      try {
        const session = await authClient.loginByCongress(congress, 'UC');
        setSession(session);
        await navigate({ to: '/', replace: true });
      } catch (error) {
        const local = authClient.session();
        if (local && local.expiresAt > Date.now()) {
          setSession(local);
          await navigate({ to: '/', replace: true });
          return;
        }
        const message = describeError(error, i18n.t('login.exchangeFailed'));
        setFailed(true);
        setReason(message);
        toast.error(message, {
          id: 'login-callback',
          duration: 8000
        });
      }
    })();
  }, [congress, navigate, setSession]);

  function retry() {
    void navigate({ to: '/login', replace: true });
  }

  function logout() {
    window.location.assign(buildOAuthLogoutUrl() ?? '/login');
  }

  return { failed, reason, retry, logout };
}
