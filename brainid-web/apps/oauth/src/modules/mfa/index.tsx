import { useRef, useState, type FormEvent } from 'react';

import { Navigate, useNavigate, useRouterState } from '@tanstack/react-router';

import { Button, Field, FieldError, FieldGroup, FieldLabel, Input, toast } from '@brainid/share-ui';
import { ShieldCheckIcon } from 'lucide-react';

import { authClient } from '../../utils/client';
import { useSession } from '../../context/session';
import { useFinishLogin } from '../../hooks/use-finish-login';
import { OAuthShell } from '../../components/oauth-shell';
import { useI18n } from '../../i18n';
import { describeError } from '../../utils/errors';

function methodMessage(twoFactor: number, t: (key: string) => string): string {
  if (twoFactor === 2) {
    return t('mfa.email');
  }
  if (twoFactor === 3) {
    return t('mfa.sms');
  }
  return t('mfa.totp');
}

export function MfaPage() {
  const { t } = useI18n();
  const navigate = useNavigate();
  const pathname = useRouterState({ select: (state) => state.location.pathname });
  const { pendingMfa, clear } = useSession();
  const finishLogin = useFinishLogin();

  const [code, setCode] = useState('');
  const [fieldError, setFieldError] = useState('');
  const [formError, setFormError] = useState('');
  const codeRef = useRef<HTMLInputElement>(null);
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!pendingMfa || submitting) {
      return;
    }
    if (!code.trim()) {
      const message = t('mfa.codeRequired');
      setFieldError(message);
      codeRef.current?.focus();
      toast.error(message, { id: 'mfa-input' });
      return;
    }
    setFieldError('');
    setFormError('');

    setSubmitting(true);

    try {
      const session = await authClient.completeMfa({
        jwtToken: pendingMfa.token,
        otpCaptcha: code.trim(),
        remeberMe: pendingMfa.rememberMe ? 'true' : undefined
      });
      finishLogin(session);
    } catch (verifyError) {
      const message = describeError(verifyError, t('mfa.failed'));
      setFormError(message);
      toast.error(message, { id: 'mfa-error', duration: 8000 });
    } finally {
      setSubmitting(false);
    }
  }

  if (!pendingMfa) {
    return pathname === '/login/mfa' ? <Navigate to="/login" search={true} replace /> : null;
  }

  return (
    <OAuthShell>
      <div className="space-y-6">
        <div className="flex flex-col items-center gap-3 text-center">
          <span className="grid size-12 place-items-center rounded-2xl bg-brand-soft text-brand">
            <ShieldCheckIcon className="size-6" />
          </span>
          <div className="space-y-1">
            <h1 className="text-xl font-semibold">{t('mfa.title')}</h1>
            <p className="text-sm text-muted-foreground">{t('mfa.subtitle')}</p>
          </div>
        </div>

        <div className="space-y-1 rounded-lg bg-muted px-3 py-2 text-center">
          <p className="text-sm text-muted-foreground">{methodMessage(pendingMfa.twoFactor, t)}</p>
          <p className="text-xs text-muted-foreground">{t('mfa.recoveryHint')}</p>
        </div>

        <form className="space-y-4" noValidate onSubmit={handleSubmit}>
          {formError ? (
            <div
              role="alert"
              className="rounded-lg border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive"
            >
              {formError}
            </div>
          ) : null}
          <FieldGroup>
            <Field>
              <FieldLabel htmlFor="otp">{t('mfa.code')}</FieldLabel>
              <Input
                id="otp"
                name="otp"
                inputMode="numeric"
                autoComplete="one-time-code"
                autoFocus
                maxLength={6}
                value={code}
                onChange={(event) => {
                  setCode(event.target.value);
                  setFormError('');
                  if (fieldError) {
                    setFieldError('');
                  }
                }}
                ref={codeRef}
                aria-invalid={fieldError ? true : undefined}
                aria-describedby={fieldError ? 'mfa-code-error' : undefined}
                required
              />
              {fieldError ? <FieldError id="mfa-code-error">{fieldError}</FieldError> : null}
            </Field>

            <Field>
              <Button type="submit" variant="brand" className="w-full" disabled={submitting}>
                {submitting ? t('mfa.submitting') : t('mfa.submit')}
              </Button>
            </Field>
          </FieldGroup>
        </form>

        <Button
          type="button"
          variant="ghost"
          className="w-full"
          onClick={() => {
            authClient.clear();
            clear();
            navigate({ to: '/login', search: true, replace: true });
          }}
        >
          {t('mfa.back')}
        </Button>
      </div>
    </OAuthShell>
  );
}
