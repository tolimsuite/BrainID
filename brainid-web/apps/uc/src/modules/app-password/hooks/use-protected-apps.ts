import { useState, type FormEvent } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { describeError } from '../../../utils/errors';
import { ucApi, type AppPasswordStatus } from '../../../utils/uc-api';
import { parseProtectedApps } from '../../../utils/validation';

type UseProtectedAppsOptions = {
  protectedText: string;
  applyStatus: (status: AppPasswordStatus) => void;
};

export function useProtectedApps({ protectedText, applyStatus }: UseProtectedAppsOptions) {
  const { t } = useI18n();
  const [saving, setSaving] = useState(false);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }
    const parsed = parseProtectedApps(protectedText);
    if (!parsed.ok) {
      toast.error(
        t(
          parsed.error === 'tooManyApps'
            ? 'appPassword.protectedTooMany'
            : 'appPassword.protectedInvalid'
        ),
        { id: 'app-password-protected' }
      );
      return;
    }
    setSaving(true);
    try {
      applyStatus(await ucApi.updateProtectedApps(parsed.value));
      toast.success(t('appPassword.protectedSaved'), { id: 'app-password-protected' });
    } catch (error) {
      toast.error(describeError(error, t('appPassword.protectedFailed')), {
        id: 'app-password-protected'
      });
    } finally {
      setSaving(false);
    }
  }

  return { saving, submit };
}
