import { useEffect, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { ucApi } from '../../../utils/uc-api';
import {
  hasPartialData,
  isEntirelyFailed,
  type OverviewLoad,
  type OverviewSnapshot
} from '../model';

export function useOverview() {
  const { t } = useI18n();
  const [load, setLoad] = useState<OverviewLoad>({ status: 'loading' });
  const [loadNonce, setLoadNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoad({ status: 'loading' });

    void (async () => {
      const [profile, mfa, passkeys, devices, tokens] = await Promise.allSettled([
        ucApi.profile(),
        ucApi.mfaStatus(),
        ucApi.passkeys(),
        ucApi.devices(1, 5),
        ucApi.tokens(0, 5)
      ]);
      if (!active) {
        return;
      }

      const snapshot: OverviewSnapshot = {
        profile: profile.status === 'fulfilled' ? profile.value : null,
        mfa: mfa.status === 'fulfilled' ? mfa.value : null,
        passkeys: passkeys.status === 'fulfilled' ? passkeys.value : null,
        devices: devices.status === 'fulfilled' ? devices.value : null,
        tokens: tokens.status === 'fulfilled' ? tokens.value : null
      };

      if (isEntirelyFailed(snapshot)) {
        setLoad({ status: 'failed' });
        toast.error(t('overview.loadFailed'), {
          id: 'overview-load',
          action: {
            label: t('common.retry'),
            onClick: () => setLoadNonce((value) => value + 1)
          }
        });
        return;
      }

      const partial = hasPartialData(snapshot);
      setLoad({ status: 'ready', snapshot, partial });
      if (partial) {
        toast.error(t('overview.partialFailed'), {
          id: 'overview-load',
          action: {
            label: t('common.retry'),
            onClick: () => setLoadNonce((value) => value + 1)
          }
        });
      }
    })();

    return () => {
      active = false;
    };
  }, [loadNonce, t]);

  function retry() {
    setLoadNonce((value) => value + 1);
  }

  return { load, retry };
}
