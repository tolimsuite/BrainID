import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react';

import { Link, useNavigate } from '@tanstack/react-router';

import type { BrainIdLoginOptions } from '@brainid/authentication';
import {
  Button,
  Field,
  FieldError,
  FieldGroup,
  FieldLabel,
  Input,
  Skeleton,
  toast
} from '@brainid/share-ui';

import { authClient } from '../../utils/client';
import { LoginLayout } from '../../components/login-layout';
import { i18n, useI18n } from '../../i18n';
import { describeError } from '../../utils/errors';

type ForgotField = 'account' | 'code' | 'password' | 'confirm';
type ForgotFieldError = { field: ForgotField; message: string };

export function ForgotPasswordPage() {
  const { t } = useI18n();
  const navigate = useNavigate();

  const [options, setOptions] = useState<BrainIdLoginOptions | null>(null);
  const [loading, setLoading] = useState(true);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [account, setAccount] = useState('');
  const [code, setCode] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [fieldError, setFieldError] = useState<ForgotFieldError | null>(null);
  const accountRef = useRef<HTMLInputElement>(null);
  const codeRef = useRef<HTMLInputElement>(null);
  const passwordRef = useRef<HTMLInputElement>(null);
  const confirmRef = useRef<HTMLInputElement>(null);
  const [sending, setSending] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [countdown, setCountdown] = useState(0);

  const loadOptions = useCallback(async () => {
    setLoading(true);
    try {
      setOptions(await authClient.loginOptions());
    } catch (optionsError) {
      const title = i18n.t('login.loadFailed');
      const description = describeError(optionsError, title);
      toast.error(title, {
        id: 'forgot-options',
        description: description === title ? undefined : description,
        duration: 8000,
        action: {
          label: i18n.t('common.retry'),
          onClick: () => {
            toast.dismiss('forgot-options');
            setReloadNonce((value) => value + 1);
          }
        }
      });
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadOptions();
  }, [loadOptions, reloadNonce]);

  useEffect(() => {
    if (countdown <= 0) {
      return;
    }
    const timer = setTimeout(() => setCountdown((value) => value - 1), 1000);
    return () => clearTimeout(timer);
  }, [countdown]);

  async function sendCode() {
    const value = account.trim();
    if (!value) {
      const message = t('forgot.accountRequired');
      setFieldError({ field: 'account', message });
      accountRef.current?.focus();
      toast.error(message, { id: 'forgot-send' });
      return;
    }
    setFieldError(null);
    setSending(true);
    try {
      await authClient.sendPasswordResetCode(value, options?.state ?? '');
      toast.success(t('forgot.codeSent'), { id: 'forgot-send' });
      setCountdown(60);
    } catch (sendError) {
      toast.error(describeError(sendError, t('forgot.failed')), { id: 'forgot-send' });
    } finally {
      setSending(false);
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) {
      return;
    }
    const value = account.trim();
    if (!value) {
      const message = t('forgot.accountRequired');
      setFieldError({ field: 'account', message });
      accountRef.current?.focus();
      toast.error(message, { id: 'forgot-submit' });
      return;
    }
    if (!code.trim()) {
      const message = t('forgot.required');
      setFieldError({ field: 'code', message });
      codeRef.current?.focus();
      toast.error(message, { id: 'forgot-submit' });
      return;
    }
    if (!password) {
      const message = t('forgot.required');
      setFieldError({ field: 'password', message });
      passwordRef.current?.focus();
      toast.error(message, { id: 'forgot-submit' });
      return;
    }
    if (!confirmPassword) {
      const message = t('forgot.required');
      setFieldError({ field: 'confirm', message });
      confirmRef.current?.focus();
      toast.error(message, { id: 'forgot-submit' });
      return;
    }
    if (password !== confirmPassword) {
      const message = t('forgot.mismatch');
      setFieldError({ field: 'confirm', message });
      confirmRef.current?.focus();
      toast.error(message, { id: 'forgot-submit' });
      return;
    }
    setFieldError(null);
    setSubmitting(true);
    try {
      await authClient.resetPassword({
        account: value,
        code: code.trim(),
        password,
        confirmPassword,
        state: options?.state ?? ''
      });
      toast.success(t('forgot.success'), { id: 'forgot-submit', duration: 6000 });
      navigate({ to: '/login', search: true, replace: true });
    } catch (resetError) {
      toast.error(describeError(resetError, t('forgot.failed')), { id: 'forgot-submit' });
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <LoginLayout institution={options?.inst}>
      <div className="p-8">
        <div className="space-y-1">
          <h1 className="text-2xl font-bold">{t('forgot.title')}</h1>
          <p className="text-sm text-muted-foreground">{t('forgot.subtitle')}</p>
        </div>

        {loading ? (
          <div className="mt-6 space-y-4">
            <Skeleton className="h-9 w-full" />
            <Skeleton className="h-9 w-full" />
            <Skeleton className="h-9 w-full" />
            <Skeleton className="h-9 w-full" />
          </div>
        ) : options ? (
          <form className="mt-6" noValidate onSubmit={handleSubmit}>
            <FieldGroup>
              <Field>
                <FieldLabel htmlFor="account">{t('forgot.account')}</FieldLabel>
                <Input
                  id="account"
                  name="account"
                  autoComplete="username"
                  placeholder={t('forgot.accountPlaceholder')}
                  value={account}
                  onChange={(event) => {
                    setAccount(event.target.value);
                    if (fieldError?.field === 'account') {
                      setFieldError(null);
                    }
                  }}
                  ref={accountRef}
                  aria-invalid={fieldError?.field === 'account' ? true : undefined}
                  aria-describedby={
                    fieldError?.field === 'account' ? 'forgot-account-error' : undefined
                  }
                  required
                />
                {fieldError?.field === 'account' ? (
                  <FieldError id="forgot-account-error">{fieldError.message}</FieldError>
                ) : null}
              </Field>

              <Field>
                <FieldLabel htmlFor="resetCode">{t('forgot.code')}</FieldLabel>
                <div className="flex items-center gap-2">
                  <Input
                    id="resetCode"
                    name="resetCode"
                    inputMode="numeric"
                    autoComplete="one-time-code"
                    value={code}
                    onChange={(event) => {
                      setCode(event.target.value);
                      if (fieldError?.field === 'code') {
                        setFieldError(null);
                      }
                    }}
                    ref={codeRef}
                    aria-invalid={fieldError?.field === 'code' ? true : undefined}
                    aria-describedby={
                      fieldError?.field === 'code' ? 'forgot-code-error' : undefined
                    }
                    required
                  />
                  <Button
                    type="button"
                    variant="outline"
                    className="shrink-0"
                    disabled={sending || countdown > 0}
                    onClick={() => void sendCode()}
                  >
                    {countdown > 0
                      ? t('forgot.resendIn', { seconds: countdown })
                      : sending
                        ? t('common.loading')
                        : t('forgot.sendCode')}
                  </Button>
                </div>
                {fieldError?.field === 'code' ? (
                  <FieldError id="forgot-code-error">{fieldError.message}</FieldError>
                ) : null}
              </Field>

              <Field>
                <FieldLabel htmlFor="newPassword">{t('forgot.newPassword')}</FieldLabel>
                <Input
                  id="newPassword"
                  name="newPassword"
                  type="password"
                  autoComplete="new-password"
                  value={password}
                  onChange={(event) => {
                    setPassword(event.target.value);
                    if (fieldError?.field === 'password') {
                      setFieldError(null);
                    }
                  }}
                  ref={passwordRef}
                  aria-invalid={fieldError?.field === 'password' ? true : undefined}
                  aria-describedby={
                    fieldError?.field === 'password' ? 'forgot-password-error' : undefined
                  }
                  required
                />
                {fieldError?.field === 'password' ? (
                  <FieldError id="forgot-password-error">{fieldError.message}</FieldError>
                ) : null}
              </Field>

              <Field>
                <FieldLabel htmlFor="confirmNewPassword">{t('forgot.confirmPassword')}</FieldLabel>
                <Input
                  id="confirmNewPassword"
                  name="confirmNewPassword"
                  type="password"
                  autoComplete="new-password"
                  value={confirmPassword}
                  onChange={(event) => {
                    setConfirmPassword(event.target.value);
                    if (fieldError?.field === 'confirm') {
                      setFieldError(null);
                    }
                  }}
                  ref={confirmRef}
                  aria-invalid={fieldError?.field === 'confirm' ? true : undefined}
                  aria-describedby={
                    fieldError?.field === 'confirm' ? 'forgot-confirm-error' : undefined
                  }
                  required
                />
                {fieldError?.field === 'confirm' ? (
                  <FieldError id="forgot-confirm-error">{fieldError.message}</FieldError>
                ) : null}
              </Field>

              <Field>
                <Button
                  type="submit"
                  className="w-full bg-brand text-brand-foreground hover:bg-brand/90"
                  disabled={submitting}
                >
                  {submitting ? t('forgot.submitting') : t('forgot.submit')}
                </Button>
              </Field>
            </FieldGroup>
          </form>
        ) : (
          <div className="mt-6 space-y-4">
            <p className="text-sm text-muted-foreground">{t('login.loadFailed')}</p>
            <Button
              type="button"
              variant="outline"
              className="w-full"
              onClick={() => setReloadNonce((value) => value + 1)}
            >
              {t('common.retry')}
            </Button>
          </div>
        )}

        <div className="mt-4 text-center">
          <Link
            to="/login"
            search={true}
            replace
            className="text-sm text-muted-foreground underline-offset-4 transition-colors duration-[var(--motion-duration-fast)] hover:text-foreground hover:underline"
          >
            {t('forgot.back')}
          </Link>
        </div>
      </div>
    </LoginLayout>
  );
}
