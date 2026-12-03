import { useState, type FormEvent } from 'react';

import { Navigate, useLocation, useNavigate } from 'react-router';

import type { BrainIdSession } from '@brainid/authentication';
import { Button, Input, Label } from '@brainid/share-ui';

import { authClient } from '../auth/client';
import { useSession } from '../auth/session';
import { useFinishLogin } from '../auth/use-finish-login';
import { AuthShell } from '../components/auth-shell';
import { ErrorAlert } from '../components/error-alert';
import { LoginSuccess } from '../components/login-success';
import { useI18n } from '../i18n';
import { describeError } from '../lib/errors';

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
  const location = useLocation();
  const navigate = useNavigate();
  const { pendingMfa, clear } = useSession();
  const finishLogin = useFinishLogin();

  const [code, setCode] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [completed, setCompleted] = useState<BrainIdSession | null>(null);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!pendingMfa || submitting) {
      return;
    }

    setSubmitting(true);
    setError('');

    try {
      const session = await authClient.completeMfa({
        jwtToken: pendingMfa.token,
        otpCaptcha: code
      });
      if (!finishLogin(session)) {
        setCompleted(session);
      }
    } catch (verifyError) {
      setError(describeError(verifyError, t('mfa.failed')));
    } finally {
      setSubmitting(false);
    }
  }

  if (completed) {
    return (
      <AuthShell>
        <LoginSuccess session={completed} />
      </AuthShell>
    );
  }

  if (!pendingMfa) {
    return <Navigate to={`/login${location.search}`} replace />;
  }

  return (
    <AuthShell>
      <div className="space-y-5">
        <div className="space-y-1">
          <h1 className="text-xl font-semibold">{t('mfa.title')}</h1>
          <p className="text-sm text-muted-foreground">{t('mfa.subtitle')}</p>
        </div>

        <p className="rounded-md bg-muted px-3 py-2 text-sm text-muted-foreground">
          {methodMessage(pendingMfa.twoFactor, t)}
        </p>

        <ErrorAlert message={error} />

        <form className="space-y-4" onSubmit={handleSubmit}>
          <div className="space-y-2">
            <Label htmlFor="otp">{t('mfa.code')}</Label>
            <Input
              id="otp"
              name="otp"
              inputMode="numeric"
              autoComplete="one-time-code"
              value={code}
              onChange={(event) => setCode(event.target.value)}
              required
            />
          </div>

          <Button type="submit" className="w-full" disabled={submitting}>
            {submitting ? t('mfa.submitting') : t('mfa.submit')}
          </Button>
        </form>

        <Button
          type="button"
          variant="ghost"
          className="w-full"
          onClick={() => {
            authClient.clear();
            clear();
            navigate(`/login${location.search}`, { replace: true });
          }}
        >
          {t('mfa.back')}
        </Button>
      </div>
    </AuthShell>
  );
}
