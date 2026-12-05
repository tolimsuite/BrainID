import { useState, type FormEvent } from 'react';

import {
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  Field,
  FieldDescription,
  FieldGroup,
  FieldLabel,
  PasswordInput,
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

  return (
    <UcShell>
      <Card>
        <CardHeader>
          <h1 className="font-heading text-2xl font-semibold">{t('password.title')}</h1>
          <CardDescription>{t('password.description')}</CardDescription>
        </CardHeader>
        <CardContent>
          {changed ? (
            <div className="space-y-4">
              <p role="status" className="text-sm text-success">
                {t('password.success')}
              </p>
              <Button
                type="button"
                variant="brand"
                onClick={() => window.location.assign('/login')}
              >
                {t('password.backToLogin')}
              </Button>
            </div>
          ) : (
            <form onSubmit={submit} className="space-y-6">
              {formError ? (
                <div
                  role="alert"
                  className="rounded-lg border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive"
                >
                  {formError}
                </div>
              ) : null}
              <FieldGroup className="max-w-md space-y-4">
                <Field>
                  <FieldLabel htmlFor="password-old">{t('password.oldPassword')}</FieldLabel>
                  <PasswordInput
                    id="password-old"
                    autoComplete="current-password"
                    showPasswordLabel={t('password.showPassword')}
                    hidePasswordLabel={t('password.hidePassword')}
                    value={oldPassword}
                    onChange={(event) => {
                      setOldPassword(event.target.value);
                      setFormError('');
                    }}
                    required
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="password-new">{t('password.newPassword')}</FieldLabel>
                  <PasswordInput
                    id="password-new"
                    autoComplete="new-password"
                    showPasswordLabel={t('password.showPassword')}
                    hidePasswordLabel={t('password.hidePassword')}
                    value={newPassword}
                    onChange={(event) => {
                      setNewPassword(event.target.value);
                      setFormError('');
                    }}
                    required
                    minLength={8}
                  />
                  <FieldDescription>{t('password.description')}</FieldDescription>
                </Field>
                <Field>
                  <FieldLabel htmlFor="password-confirm">
                    {t('password.confirmPassword')}
                  </FieldLabel>
                  <PasswordInput
                    id="password-confirm"
                    autoComplete="new-password"
                    showPasswordLabel={t('password.showPassword')}
                    hidePasswordLabel={t('password.hidePassword')}
                    value={confirmPassword}
                    onChange={(event) => {
                      setConfirmPassword(event.target.value);
                      setFormError('');
                    }}
                    required
                    minLength={8}
                  />
                </Field>
              </FieldGroup>
              <Button type="submit" variant="brand" disabled={saving}>
                {t('password.submit')}
              </Button>
            </form>
          )}
        </CardContent>
      </Card>
    </UcShell>
  );
}