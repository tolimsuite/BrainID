import { useEffect, useState, type FormEvent } from 'react';

import { Link, useNavigate } from '@tanstack/react-router';

import {
  Button,
  Field,
  FieldGroup,
  FieldLabel,
  Input,
  PasswordInput,
  toast
} from '@brainid/share-ui';

import { AuthShell } from '../../components/auth-shell';
import { useI18n } from '../../i18n';
import { describeError } from '../../utils/errors';
import { oauthClient } from '../../utils/oauth-client';

export function ForgotPasswordPage() {
  const { t } = useI18n();
  const navigate = useNavigate();
  const [state, setState] = useState('');
  const [account, setAccount] = useState('');
  const [code, setCode] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [sending, setSending] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [countdown, setCountdown] = useState(0);
  const [formError, setFormError] = useState('');

  useEffect(() => {
    void oauthClient
      .loginOptions()
      .then((options) => setState(options.state ?? ''))
      .catch(() => setState(''));
  }, []);

  useEffect(() => {
    if (countdown <= 0) {
      return;
    }
    const timer = setTimeout(() => setCountdown((value) => value - 1), 1000);
    return () => clearTimeout(timer);
  }, [countdown]);

  async function sendCode() {
    if (!account.trim()) {
      toast.error(t('common.required'), { id: 'forgot-send' });
      return;
    }
    setSending(true);
    try {
      await oauthClient.sendPasswordResetCode(account.trim(), state);
      toast.success(t('forgot.sent'), { id: 'forgot-send' });
      setCountdown(60);
    } catch (error) {
      toast.error(describeError(error, t('forgot.failed')), { id: 'forgot-send' });
    } finally {
      setSending(false);
    }
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) {
      return;
    }
    if (password !== confirmPassword) {
      setFormError(t('forgot.mismatch'));
      toast.error(t('forgot.mismatch'), { id: 'forgot-submit' });
      return;
    }
    setFormError('');
    setSubmitting(true);
    try {
      await oauthClient.resetPassword({
        account: account.trim(),
        code: code.trim(),
        password,
        confirmPassword,
        state
      });
      toast.success(t('forgot.success'), { id: 'forgot-submit', duration: 6000 });
      await navigate({ to: '/login', search: true, replace: true });
    } catch (error) {
      const message = describeError(error, t('forgot.failed'));
      setFormError(message);
      toast.error(message, { id: 'forgot-submit', duration: 8000 });
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <AuthShell>
      <h1 className="text-lg font-semibold">{t('forgot.title')}</h1>
      <form onSubmit={submit} className="w-full space-y-4 text-left">
        {formError ? (
          <div
            role="alert"
            className="rounded-lg border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive"
          >
            {formError}
          </div>
        ) : null}
        <FieldGroup className="space-y-4">
          <Field>
            <FieldLabel htmlFor="forgot-account">{t('forgot.account')}</FieldLabel>
            <Input
              id="forgot-account"
              autoComplete="username"
              value={account}
              onChange={(event) => setAccount(event.target.value)}
              required
            />
          </Field>
          <Field>
            <FieldLabel htmlFor="forgot-code">{t('forgot.code')}</FieldLabel>
            <div className="flex gap-2">
              <Input
                id="forgot-code"
                inputMode="numeric"
                autoComplete="one-time-code"
                value={code}
                onChange={(event) => setCode(event.target.value)}
                required
              />
              <Button
                type="button"
                variant="outline"
                disabled={sending || countdown > 0}
                onClick={sendCode}
              >
                {countdown > 0 ? `${countdown}s` : t('forgot.sendCode')}
              </Button>
            </div>
          </Field>
          <Field>
            <FieldLabel htmlFor="forgot-password">{t('forgot.newPassword')}</FieldLabel>
            <PasswordInput
              id="forgot-password"
              autoComplete="new-password"
              showPasswordLabel={t('password.showPassword')}
              hidePasswordLabel={t('password.hidePassword')}
              value={password}
              onChange={(event) => {
                setPassword(event.target.value);
                setFormError('');
              }}
              required
              minLength={8}
            />
          </Field>
          <Field>
            <FieldLabel htmlFor="forgot-confirm">{t('forgot.confirmPassword')}</FieldLabel>
            <PasswordInput
              id="forgot-confirm"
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
        <Button type="submit" variant="brand" className="w-full" disabled={submitting}>
          {t('forgot.submit')}
        </Button>
        <p className="text-center text-xs text-muted-foreground">
          <Link to="/login" className="underline-offset-4 hover:underline">
            {t('forgot.backToLogin')}
          </Link>
        </p>
      </form>
    </AuthShell>
  );
}
