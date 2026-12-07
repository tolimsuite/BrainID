import { useState, type FormEvent } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { describeError } from '../../../utils/errors';
import { ucApi, type AppPasswordStatus } from '../../../utils/uc-api';
import { validateAppPasswordForm } from '../../../utils/validation';
import {
  APP_PASSWORD_ERROR_KEYS,
  emptyAppPasswordForm,
  type AppPasswordFormValues
} from '../model';

type UseAppPasswordFormOptions = {
  applyStatus: (status: AppPasswordStatus) => void;
};

export function useAppPasswordForm({ applyStatus }: UseAppPasswordFormOptions) {
  const { t } = useI18n();
  const [form, setForm] = useState<AppPasswordFormValues>(emptyAppPasswordForm);
  const [formError, setFormError] = useState('');
  const [saving, setSaving] = useState(false);

  function update(field: keyof AppPasswordFormValues, value: string) {
    setForm((current) => ({ ...current, [field]: value }));
    setFormError('');
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }
    const failure = validateAppPasswordForm(
      form.oldPassword,
      form.newPassword,
      form.confirmPassword
    );
    if (failure) {
      const message = t(APP_PASSWORD_ERROR_KEYS[failure]);
      setFormError(message);
      toast.error(message, { id: 'app-password-save' });
      return;
    }
    setFormError('');
    setSaving(true);
    try {
      applyStatus(await ucApi.setAppPassword(form));
      setForm(emptyAppPasswordForm);
      toast.success(t('appPassword.saved'), { id: 'app-password-save' });
    } catch (error) {
      const message = describeError(error, t('appPassword.saveFailed'));
      setFormError(message);
      toast.error(message, { id: 'app-password-save', duration: 8000 });
    } finally {
      setSaving(false);
    }
  }

  return { form, formError, saving, update, submit };
}
