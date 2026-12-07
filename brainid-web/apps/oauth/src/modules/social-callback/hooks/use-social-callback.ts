import { useEffect, useRef, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useFinishLogin } from '../../../hooks/use-finish-login';
import { i18n } from '../../../i18n';
import { authClient } from '../../../utils/client';
import { describeError } from '../../../utils/errors';
import { takeSocialLoginSearch } from '../../../utils/social-login';
import { AUTH_REQUEST_TIMEOUT_MS } from '../../../utils/timeouts';

export function useSocialCallback(provider: string, search: Record<string, string>) {
  const finishLogin = useFinishLogin();
  const started = useRef(false);
  const [failed, setFailed] = useState(false);
  const [retrySearch] = useState(() => takeSocialLoginSearch() ?? '');

  useEffect(() => {
    if (started.current) {
      return;
    }
    started.current = true;

    let settled = false;
    const fail = () => {
      setFailed(true);
      toast.error(i18n.t('login.socialFailed'), { id: 'social-callback' });
    };
    const timer = window.setTimeout(() => {
      if (!settled) {
        settled = true;
        fail();
      }
    }, AUTH_REQUEST_TIMEOUT_MS);

    authClient
      .socialCallback(provider, search)
      .then((session) => {
        if (settled) {
          return;
        }
        settled = true;
        window.clearTimeout(timer);
        finishLogin(session, retrySearch || undefined);
      })
      .catch((socialError) => {
        if (settled) {
          return;
        }
        settled = true;
        window.clearTimeout(timer);
        setFailed(true);
        toast.error(describeError(socialError, i18n.t('login.socialFailed')), {
          id: 'social-callback'
        });
      });

    return () => {
      window.clearTimeout(timer);
    };
  }, [finishLogin, search, provider, retrySearch]);

  return { failed, retrySearch };
}
