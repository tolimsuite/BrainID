import { useCallback, useEffect, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { describeError } from '../../../utils/errors';
import { ucApi, type AppPasswordStatus } from '../../../utils/uc-api';

export function useAppPasswordStatus() {
  const { t } = useI18n();
  const [status, setStatus] = useState<AppPasswordStatus | null>(null);
  const [protectedText, setProtectedText] = useState('');
  const [loadFailed, setLoadFailed] = useState(false);
  const [loadNonce, setLoadNonce] = useState(0);

  const applyStatus = useCallback((next: AppPasswordStatus) => {
    setStatus(next);
    setProtectedText(next.protectedApps.join('\n'));
  }, []);

  useEffect(() => {
    void (async () => {
      try {
        setLoadFailed(false);
        applyStatus(await ucApi.appPasswordStatus());
      } catch (error) {
        setLoadFailed(true);
        toast.error(describeError(error, t('appPassword.loadFailed')), {
          id: 'app-password-load'
        });
      }
    })();
  }, [applyStatus, loadNonce, t]);

  function retry() {
    setLoadNonce((value) => value + 1);
  }

  return {
    status,
    protectedText,
    setProtectedText,
    loadFailed,
    applyStatus,
    retry
  };
}
