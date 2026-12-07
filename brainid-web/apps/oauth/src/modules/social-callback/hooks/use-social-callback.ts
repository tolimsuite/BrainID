import { useEffect, useRef, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useFinishLogin } from '../../../hooks/use-finish-login';
import { i18n } from '../../../i18n';
import { authClient } from '../../../utils/client';
import { describeError } from '../../../utils/errors';
import { takeSocialLoginSearch } from '../../../utils/social-login';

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

    authClient
      .socialCallback(provider, search)
      .then((session) => {
        finishLogin(session, retrySearch || undefined);
      })
      .catch((socialError) => {
        setFailed(true);
        toast.error(describeError(socialError, i18n.t('login.socialFailed')), {
          id: 'social-callback'
        });
      });
  }, [finishLogin, search, provider, retrySearch]);

  return { failed, retrySearch };
}
