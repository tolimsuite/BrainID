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
  setOldPassword: (value: string) => void;
  setNewPassword: (value: string) => void;
  setConfirmPassword: (value: string) => void;
  submit: (event: FormEvent<HTMLFormElement>) => Promise<void>;
};

export function usePasswordChange(): PasswordFormController {
  const { t } = useI18n();
  const [oldPassword, setOldPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [saving, setSaving] = useState(false);
  const [changed, setChanged] = useState(false);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }
    if (newPassword !== confirmPassword) {
      toast.error(t('password.mismatch'), { id: 'password-save' });
      return;
    }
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
    setOldPassword,
    setNewPassword,
    setConfirmPassword,
    submit
  };
}
