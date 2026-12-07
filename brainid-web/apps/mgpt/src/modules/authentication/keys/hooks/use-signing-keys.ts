import { useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import {
  activateSigningKey,
  retireSigningKey,
  type SigningKey
} from '../../../../services/signing-keys';
import { describeError } from '../../../../utils/errors';

export function useSigningKeys() {
  const { t } = useI18n();
  const [refreshKey, setRefreshKey] = useState(0);

  function refresh() {
    setRefreshKey((value) => value + 1);
  }

  async function activate(row: SigningKey) {
    try {
      await activateSigningKey(row.id);
      toast.success(t('signingKeys.activated'), { id: 'signing-key-action' });
      refresh();
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), { id: 'signing-key-action' });
    }
  }

  async function retire(row: SigningKey) {
    try {
      await retireSigningKey(row.id);
      toast.success(t('signingKeys.retired'), { id: 'signing-key-action' });
      refresh();
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), { id: 'signing-key-action' });
    }
  }

  return { refreshKey, refresh, activate, retire };
}
