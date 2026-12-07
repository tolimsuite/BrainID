import { useCallback, useEffect, useState } from 'react';

import type { InvitationValidation } from '@brainid/authentication';
import { toast } from '@brainid/share-ui';

import { i18n } from '../../../i18n';
import { authClient } from '../../../utils/client';
import { localizeError } from '../../../utils/errors';

export type InvitationLoadStage = 'loading' | 'invalid' | 'error' | 'ready';

export function useInvitation(token: string) {
  const [stage, setStage] = useState<InvitationLoadStage>('loading');
  const [validation, setValidation] = useState<InvitationValidation | null>(null);
  const [loadError, setLoadError] = useState('');
  const [reloadNonce, setReloadNonce] = useState(0);

  useEffect(() => {
    if (!token) {
      setStage('invalid');
      return undefined;
    }
    let cancelled = false;
    setStage('loading');
    setLoadError('');

    void authClient
      .validateInvitation(token)
      .then((result) => {
        if (cancelled) {
          return;
        }
        if (!result.valid) {
          setStage('invalid');
          return;
        }
        setValidation(result);
        setStage('ready');
      })
      .catch((error) => {
        if (cancelled) {
          return;
        }
        const message = localizeError(error, i18n.t('invitation.loadFailed'), (key) => i18n.t(key));
        setLoadError(message);
        setStage('error');
        toast.error(message, { id: 'invitation-load', duration: 8000 });
      });

    return () => {
      cancelled = true;
    };
  }, [token, reloadNonce]);

  const retry = useCallback(() => setReloadNonce((value) => value + 1), []);

  return { stage, validation, loadError, retry };
}
