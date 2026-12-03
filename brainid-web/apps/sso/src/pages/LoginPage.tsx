import { useCallback, useEffect, useState, type FormEvent } from 'react';

import { useLocation, useNavigate } from 'react-router';

import type { BrainIdLoginOptions, BrainIdSession } from '@brainid/authentication';
import { Button, Checkbox, Input, Label, Skeleton } from '@brainid/share-ui';

import { authClient } from '../auth/client';
import { useSession } from '../auth/session';
import { useFinishLogin } from '../auth/use-finish-login';
import { AuthShell } from '../components/auth-shell';
import { ErrorAlert } from '../components/error-alert';
import { LoginSuccess } from '../components/login-success';
import { i18n, useI18n } from '../i18n';
import { describeError } from '../lib/errors';

function captchaEnabled(options: BrainIdLoginOptions | null): boolean {
  return Boolean(options?.captcha && options.captcha !== 'NONE');
}

function toCaptchaSource(image: string | undefined): string {
  if (!image) {
    return '';
  }
  return image.startsWith('data:') ? image : `data:image/png;base64,${image}`;
}

export function LoginPage() {
  const { t } = useI18n();
  const navigate = useNavigate();
  const location = useLocation();
  const { setPendingMfa } = useSession();
  const finishLogin = useFinishLogin();

  const [options, setOptions] = useState<BrainIdLoginOptions | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [captcha, setCaptcha] = useState('');
  const [rememberMe, setRememberMe] = useState(false);
  const [captchaImage, setCaptchaImage] = useState('');
  const [captchaState, setCaptchaState] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [completed, setCompleted] = useState<BrainIdSession | null>(null);

  const loadCaptcha = useCallback(async (current: BrainIdLoginOptions | null) => {
    if (!current || !captchaEnabled(current)) {
      return;
    }
    try {
      const image = await authClient.captcha(current.captcha ?? '', current.state ?? '');
      setCaptchaImage(toCaptchaSource(image.image));
      setCaptchaState(image.state ?? current.state ?? '');
    } catch (captchaError) {
      setError(describeError(captchaError, i18n.t('login.captchaFailed')));
    }
  }, []);

  const loadOptions = useCallback(async () => {
    setLoading(true);
    setLoadError('');
    try {
      const next = await authClient.loginOptions();
      setOptions(next);
      setCaptchaState(next.state ?? '');
      await loadCaptcha(next);
    } catch (optionsError) {
      setLoadError(describeError(optionsError, i18n.t('login.loadFailed')));
    } finally {
      setLoading(false);
    }
  }, [loadCaptcha]);

  useEffect(() => {
    void loadOptions();
  }, [loadOptions]);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!options || submitting) {
      return;
    }

    setSubmitting(true);
    setError('');

    try {
      const session = await authClient.signIn({
        authType: 'normal',
        username,
        password,
        state: captchaState || options.state,
        captcha: captchaEnabled(options) ? captcha : undefined,
        remeberMe: rememberMe ? 'true' : undefined
      });

      if ((session.twoFactor ?? 0) > 0) {
        setPendingMfa({ token: session.accessToken, twoFactor: session.twoFactor ?? 0 });
        navigate({ pathname: '/login/mfa', search: location.search });
        return;
      }

      if (!finishLogin(session)) {
        setCompleted(session);
      }
    } catch (signInError) {
      setError(describeError(signInError, t('login.failed')));
      setCaptcha('');
      void loadCaptcha(options);
    } finally {
      setSubmitting(false);
    }
  }

  if (completed) {
    return (
      <AuthShell institution={options?.inst}>
        <LoginSuccess session={completed} />
      </AuthShell>
    );
  }

  if (loading) {
    return (
      <AuthShell>
        <div className="space-y-4">
          <p className="text-sm text-muted-foreground">{t('login.loading')}</p>
          <Skeleton className="h-9 w-full" />
          <Skeleton className="h-9 w-full" />
          <Skeleton className="h-9 w-full" />
        </div>
      </AuthShell>
    );
  }

  if (loadError) {
    return (
      <AuthShell>
        <div className="space-y-4">
          <h1 className="text-xl font-semibold">{t('login.title')}</h1>
          <ErrorAlert message={loadError} />
          <Button type="button" className="w-full" onClick={() => void loadOptions()}>
            {t('common.retry')}
          </Button>
        </div>
      </AuthShell>
    );
  }

  return (
    <AuthShell institution={options?.inst}>
      <div className="space-y-5">
        <div className="space-y-1">
          <h1 className="text-xl font-semibold">{t('login.title')}</h1>
          <p className="text-sm text-muted-foreground">{t('login.subtitle')}</p>
        </div>

        <ErrorAlert message={error} />

        <form className="space-y-4" onSubmit={handleSubmit}>
          <div className="space-y-2">
            <Label htmlFor="username">{t('login.username')}</Label>
            <Input
              id="username"
              name="username"
              autoComplete="username"
              value={username}
              onChange={(event) => setUsername(event.target.value)}
              required
            />
          </div>

          <div className="space-y-2">
            <Label htmlFor="password">{t('login.password')}</Label>
            <Input
              id="password"
              name="password"
              type="password"
              autoComplete="current-password"
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              required
            />
          </div>

          {captchaEnabled(options) ? (
            <div className="space-y-2">
              <Label htmlFor="captcha">{t('login.captcha')}</Label>
              <div className="flex items-center gap-2">
                <Input
                  id="captcha"
                  name="captcha"
                  autoComplete="off"
                  value={captcha}
                  onChange={(event) => setCaptcha(event.target.value)}
                  required
                />
                <button
                  type="button"
                  className="h-9 w-24 shrink-0 overflow-hidden rounded-md border bg-muted"
                  aria-label={t('login.captchaRefresh')}
                  onClick={() => void loadCaptcha(options)}
                >
                  {captchaImage ? (
                    <img
                      src={captchaImage}
                      alt={t('login.captcha')}
                      className="h-full w-full object-cover"
                    />
                  ) : (
                    <Skeleton className="h-full w-full" />
                  )}
                </button>
              </div>
            </div>
          ) : null}

          <div className="flex items-center gap-2">
            <Checkbox
              id="rememberMe"
              checked={rememberMe}
              onCheckedChange={(value) => setRememberMe(value === true)}
            />
            <Label htmlFor="rememberMe">{t('login.rememberMe')}</Label>
          </div>

          <Button type="submit" className="w-full" disabled={submitting}>
            {submitting ? t('login.submitting') : t('login.submit')}
          </Button>
        </form>
      </div>
    </AuthShell>
  );
}
