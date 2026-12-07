import { useState, type FormEvent } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { describeError } from '../../../utils/errors';
import { ucApi } from '../../../utils/uc-api';

export type PasswordFormController = {
  oldPassword: string;
  newPassword: string;
  confirmPassword: string;
  saving: boolean;
  changed: boolean;
  formError: string;
  setOldPassword: (value: string) => void;
  setNewPassword: (value: string) => void;
  setConfirmPassword: (value: string) => void;
  setFormError: (message: string) => void;
  submit: (event: FormEvent<HTMLFormElement>) => Promise<void>;
};

export function usePasswordChange(): PasswordFormController {
  const { t } = useI18n();
  const [oldPassword, setOldPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [saving, setSaving] = useState(false);
  const [changed, setChanged] = useState(false);
  const [formError, setFormError] = useState('');

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }
    if (newPassword !== confirmPassword) {
      setFormError(t('password.mismatch'));
      toast.error(t('password.mismatch'), { id: 'password-save' });
      return;
    }
    setFormError('');
    setSaving(true);
    try {
      await ucApi.changePassword({ oldPassword, newPassword, confirmPassword });
      setOldPassword('');
      setNewPassword('');
      setConfirmPassword('');
      setChanged(true);
      toast.success(t('password.success'), { id: 'password-save', duration: 8000 });
    } catch (error) {
      const message = describeError(error, t('password.failed'));
      setFormError(message);
      toast.error(message, {
        id: 'password-save',
        duration: 8000
      });
    } finally {
      setSaving(false);
    }
  }

  return {
    oldPassword,
    newPassword,
    confirmPassword,
    saving,
    changed,
    formError,
    setOldPassword,
    setNewPassword,
    setConfirmPassword,
    setFormError,
    submit
  };
}
