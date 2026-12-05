import { useState, type FormEvent } from 'react';

import {
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
  Field,
  FieldGroup,
  FieldLabel,
  Input,
  toast
} from '@brainid/share-ui';

import { UcShell } from '../../components/uc-shell';
import { useI18n } from '../../i18n';
import { describeError } from '../../utils/errors';
import { ucApi } from '../../utils/uc-api';

export function PasswordPage() {
  const { t } = useI18n();
  const [oldPassword, setOldPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [saving, setSaving] = useState(false);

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
      toast.success(t('password.success'), { id: 'password-save' });
      window.setTimeout(() => {
        window.location.assign('/login');
      }, 1200);
    } catch (error) {
      toast.error(describeError(error, t('password.failed')), {
        id: 'password-save',
        duration: 8000
      });
    } finally {
      setSaving(false);
    }
  }

  return (
    <UcShell>
      <Card>
        <CardHeader>
          <CardTitle>{t('password.title')}</CardTitle>
          <CardDescription>{t('password.description')}</CardDescription>
        </CardHeader>
        <CardContent>
          <form onSubmit={submit} className="space-y-6">
            <FieldGroup className="max-w-md space-y-4">
              <Field>
                <FieldLabel htmlFor="password-old">{t('password.oldPassword')}</FieldLabel>
                <Input
                  id="password-old"
                  type="password"
                  autoComplete="current-password"
                  value={oldPassword}
                  onChange={(event) => setOldPassword(event.target.value)}
                  required
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="password-new">{t('password.newPassword')}</FieldLabel>
                <Input
                  id="password-new"
                  type="password"
                  autoComplete="new-password"
                  value={newPassword}
                  onChange={(event) => setNewPassword(event.target.value)}
                  required
                  minLength={8}
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="password-confirm">
                  {t('password.confirmPassword')}
                </FieldLabel>
                <Input
                  id="password-confirm"
                  type="password"
                  autoComplete="new-password"
                  value={confirmPassword}
                  onChange={(event) => setConfirmPassword(event.target.value)}
                  required
                  minLength={8}
                />
              </Field>
            </FieldGroup>
            <Button type="submit" disabled={saving}>
              {t('password.submit')}
            </Button>
          </form>
        </CardContent>
      </Card>
    </UcShell>
  );
}