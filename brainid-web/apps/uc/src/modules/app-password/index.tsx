import { useEffect, useState, type FormEvent } from 'react';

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
  Skeleton,
  StatusBadge,
  Textarea,
  toast
} from '@brainid/share-ui';

import { ConfirmDialog } from '../../components/confirm-dialog';
import { UcShell } from '../../components/uc-shell';
import { useI18n } from '../../i18n';
import { describeError } from '../../utils/errors';
import { ucApi, type AppPasswordStatus } from '../../utils/uc-api';
import {
  parseProtectedApps,
  validateAppPasswordForm,
  type AppPasswordFailure
} from '../../utils/validation';

const ERROR_KEYS: Record<AppPasswordFailure, string> = {
  required: 'appPassword.formRequired',
  tooShort: 'appPassword.formTooShort',
  tooLong: 'appPassword.formTooLong',
  mismatch: 'appPassword.formMismatch'
};

type AppPasswordForm = {
  oldPassword: string;
  newPassword: string;
  confirmPassword: string;
};

const emptyForm: AppPasswordForm = { oldPassword: '', newPassword: '', confirmPassword: '' };

export function AppPasswordPage() {
  const { t } = useI18n();
  const [status, setStatus] = useState<AppPasswordStatus | null>(null);
  const [loadFailed, setLoadFailed] = useState(false);
  const [loadNonce, setLoadNonce] = useState(0);
  const [form, setForm] = useState<AppPasswordForm>(emptyForm);
  const [formError, setFormError] = useState('');
  const [saving, setSaving] = useState(false);
  const [clearing, setClearing] = useState(false);
  const [clearOpen, setClearOpen] = useState(false);
  const [protectedText, setProtectedText] = useState('');
  const [protectedSaving, setProtectedSaving] = useState(false);

  function applyStatus(next: AppPasswordStatus) {
    setStatus(next);
    setProtectedText(next.protectedApps.join('\n'));
  }

  async function load() {
    try {
      setLoadFailed(false);
      applyStatus(await ucApi.appPasswordStatus());
    } catch (error) {
      setLoadFailed(true);
      toast.error(describeError(error, t('appPassword.loadFailed')), {
        id: 'app-password-load'
      });
    }
  }

  useEffect(() => {
    void load();
  }, [loadNonce, t]);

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
      const message = t(ERROR_KEYS[failure]);
      setFormError(message);
      toast.error(message, { id: 'app-password-save' });
      return;
    }
    setFormError('');
    setSaving(true);
    try {
      applyStatus(await ucApi.setAppPassword(form));
      setForm(emptyForm);
      toast.success(t('appPassword.saved'), { id: 'app-password-save' });
    } catch (error) {
      const message = describeError(error, t('appPassword.saveFailed'));
      setFormError(message);
      toast.error(message, { id: 'app-password-save', duration: 8000 });
    } finally {
      setSaving(false);
    }
  }

  async function clear() {
    setClearOpen(false);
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

  async function saveProtected(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (protectedSaving) {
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
    setProtectedSaving(true);
    try {
      applyStatus(await ucApi.updateProtectedApps(parsed.value));
      toast.success(t('appPassword.protectedSaved'), { id: 'app-password-protected' });
    } catch (error) {
      toast.error(describeError(error, t('appPassword.protectedFailed')), {
        id: 'app-password-protected'
      });
    } finally {
      setProtectedSaving(false);
    }
  }

  return (
    <UcShell>
      <div className="space-y-6">
        <Card>
          <CardHeader>
            <h1 className="font-heading text-2xl font-semibold">{t('appPassword.title')}</h1>
            <CardDescription>{t('appPassword.description')}</CardDescription>
          </CardHeader>
          <CardContent className="space-y-6">
            {loadFailed ? (
              <div
                role="alert"
                className="flex flex-col items-start gap-3 rounded-lg border border-destructive/30 bg-destructive/10 p-4 text-sm text-destructive sm:flex-row sm:items-center sm:justify-between"
              >
                <span>{t('appPassword.loadFailed')}</span>
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => setLoadNonce((value) => value + 1)}
                >
                  {t('common.retry')}
                </Button>
              </div>
            ) : !status ? (
              <Skeleton className="h-32 w-full" />
            ) : (
              <>
                <div className="flex flex-wrap items-center gap-3">
                  <StatusBadge tone={status.configured ? 'success' : 'neutral'}>
                    {status.configured
                      ? t('appPassword.configured')
                      : t('appPassword.notConfigured')}
                  </StatusBadge>
                  {status.configured ? (
                    <Button
                      type="button"
                      variant="destructive"
                      size="sm"
                      disabled={clearing}
                      onClick={() => setClearOpen(true)}
                    >
                      {t('appPassword.clear')}
                    </Button>
                  ) : null}
                </div>
                <form onSubmit={submit} className="space-y-4" aria-busy={saving}>
                  {formError ? (
                    <p role="alert" className="text-sm text-destructive">
                      {formError}
                    </p>
                  ) : null}
                  <FieldGroup className="max-w-md gap-4">
                    <Field>
                      <FieldLabel htmlFor="app-password-old">
                        {t('appPassword.oldPassword')}
                      </FieldLabel>
                      <PasswordInput
                        id="app-password-old"
                        autoComplete="current-password"
                        showPasswordLabel={t('password.showPassword')}
                        hidePasswordLabel={t('password.hidePassword')}
                        value={form.oldPassword}
                        onChange={(event) => {
                          setForm((current) => ({
                            ...current,
                            oldPassword: event.target.value
                          }));
                          setFormError('');
                        }}
                        required
                      />
                      <FieldDescription>{t('appPassword.oldPasswordHint')}</FieldDescription>
                    </Field>
                    <Field>
                      <FieldLabel htmlFor="app-password-new">
                        {t('appPassword.newPassword')}
                      </FieldLabel>
                      <PasswordInput
                        id="app-password-new"
                        autoComplete="new-password"
                        showPasswordLabel={t('password.showPassword')}
                        hidePasswordLabel={t('password.hidePassword')}
                        value={form.newPassword}
                        onChange={(event) => {
                          setForm((current) => ({
                            ...current,
                            newPassword: event.target.value
                          }));
                          setFormError('');
                        }}
                        required
                        minLength={6}
                        maxLength={128}
                      />
                      <FieldDescription>{t('appPassword.passwordHint')}</FieldDescription>
                    </Field>
                    <Field>
                      <FieldLabel htmlFor="app-password-confirm">
                        {t('appPassword.confirmPassword')}
                      </FieldLabel>
                      <PasswordInput
                        id="app-password-confirm"
                        autoComplete="new-password"
                        showPasswordLabel={t('password.showPassword')}
                        hidePasswordLabel={t('password.hidePassword')}
                        value={form.confirmPassword}
                        onChange={(event) => {
                          setForm((current) => ({
                            ...current,
                            confirmPassword: event.target.value
                          }));
                          setFormError('');
                        }}
                        required
                        minLength={6}
                        maxLength={128}
                      />
                    </Field>
                  </FieldGroup>
                  <Button type="submit" variant="brand" disabled={saving}>
                    {t('appPassword.save')}
                  </Button>
                </form>
              </>
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <h2 className="font-heading text-xl font-semibold">
              {t('appPassword.protectedTitle')}
            </h2>
            <CardDescription>{t('appPassword.protectedDescription')}</CardDescription>
          </CardHeader>
          <CardContent>
            {loadFailed || !status ? null : (
              <form onSubmit={saveProtected} className="space-y-4" aria-busy={protectedSaving}>
                <Field>
                  <FieldLabel htmlFor="app-password-protected">
                    {t('appPassword.protectedApps')}
                  </FieldLabel>
                  <Textarea
                    id="app-password-protected"
                    rows={4}
                    value={protectedText}
                    placeholder={'app-id-1\napp-id-2'}
                    onChange={(event) => setProtectedText(event.target.value)}
                  />
                  <FieldDescription>{t('appPassword.protectedHint')}</FieldDescription>
                </Field>
                <Button type="submit" variant="brand" disabled={protectedSaving}>
                  {t('common.save')}
                </Button>
              </form>
            )}
          </CardContent>
        </Card>
      </div>

      <ConfirmDialog
        open={clearOpen}
        title={t('appPassword.clear')}
        description={t('appPassword.clearConfirm')}
        confirmLabel={t('appPassword.clear')}
        cancelLabel={t('common.cancel')}
        destructive
        onConfirm={() => void clear()}
        onOpenChange={setClearOpen}
      />
    </UcShell>
  );
}
