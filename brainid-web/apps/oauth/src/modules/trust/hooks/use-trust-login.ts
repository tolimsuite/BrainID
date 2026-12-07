import { useEffect, useRef, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useFinishLogin } from '../../../hooks/use-finish-login';
import { i18n } from '../../../i18n';
import { authClient } from '../../../utils/client';
import { describeError } from '../../../utils/errors';
import { AUTH_REQUEST_TIMEOUT_MS } from '../../../utils/timeouts';

export function useTrustLogin(ticket: string) {
  const finishLogin = useFinishLogin();
  const started = useRef(false);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    if (started.current) {
      return;
    }
    started.current = true;

    if (!ticket) {
      setFailed(true);
      toast.error(i18n.t('trust.failed'), { id: 'trust-error' });
      return;
    }

    let settled = false;
    const timer = window.setTimeout(() => {
      if (!settled) {
        settled = true;
        setFailed(true);
        toast.error(i18n.t('trust.failed'), { id: 'trust-error' });
      }
    }, AUTH_REQUEST_TIMEOUT_MS);

    authClient
      .trust(ticket)
      .then((session) => {
        if (settled) {
          return;
        }
        settled = true;
        window.clearTimeout(timer);
        finishLogin(session);
      })
      .catch((trustError) => {
        if (settled) {
          return;
        }
        settled = true;
        window.clearTimeout(timer);
        setFailed(true);
        toast.error(describeError(trustError, i18n.t('trust.failed')), {
          id: 'trust-error'
        });
      });

    return () => {
      window.clearTimeout(timer);
    };
  }, [finishLogin, ticket]);

  return failed;
}
