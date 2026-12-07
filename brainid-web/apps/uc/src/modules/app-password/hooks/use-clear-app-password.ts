import { useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { describeError } from '../../../utils/errors';
import { ucApi, type AppPasswordStatus } from '../../../utils/uc-api';

type UseClearAppPasswordOptions = {
  applyStatus: (status: AppPasswordStatus) => void;
};

export function useClearAppPassword({ applyStatus }: UseClearAppPasswordOptions) {
  const { t } = useI18n();
  const [clearing, setClearing] = useState(false);

  async function clear() {
    setClearing(true);
    try {
      applyStatus(await ucApi.clearAppPassword());
      toast.success(t('appPassword.cleared'), { id: 'app-password-clear' });
    } catch (error) {
      toast.error(describeError(error, t('appPassword.clearFailed')), {
        id: 'app-password-clear'
      });
    } finally {
      setClearing(false);
    }
  }

  return { clearing, clear };
}
