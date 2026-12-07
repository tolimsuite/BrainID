import { useEffect, useRef, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useFinishLogin } from '../../../hooks/use-finish-login';
import { i18n } from '../../../i18n';
import { authClient } from '../../../utils/client';
import { describeError } from '../../../utils/errors';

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

    authClient
      .trust(ticket)
      .then((session) => {
        finishLogin(session);
      })
      .catch((trustError) => {
        setFailed(true);
        toast.error(describeError(trustError, i18n.t('trust.failed')), {
          id: 'trust-error'
        });
      });
  }, [finishLogin, ticket]);

  return failed;
}
