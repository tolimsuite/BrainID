import QRCode from 'qrcode';
import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react';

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

const QR_FAILED_STATES = ['EXPIRED', 'FAILED', 'INVALID', 'UNAVAILABLE'];

function qrStatusText(state: string, message: string, t: (key: string) => string): string {
  switch (state) {
    case 'PENDING':
      return t('login.qrWaiting');
    case 'SCANNED':
      return t('login.qrScanned');
    case 'EXPIRED':
      return t('login.qrExpired');
    case 'AUTHORIZED':
      return t('login.qrSuccessHint');
    case 'FAILED':
    case 'INVALID':
      return message || t('login.qrFailed');
    case 'UNAVAILABLE':
      return message || t('login.qrUnavailable');
    default:
      return t('common.loading');
  }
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
  const [qrNonce, setQrNonce] = useState(0);
  const [qrImage, setQrImage] = useState('');
  const [qrState, setQrState] = useState('IDLE');
  const [qrMessage, setQrMessage] = useState('');
  const qrNotice = new URLSearchParams(location.search).get('qr');
  const finishLoginRef = useRef(finishLogin);
  finishLoginRef.current = finishLogin;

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

  useEffect(() => {
    if (qrNotice) {
      return;
    }

    let cancelled = false;
    let timer: ReturnType<typeof setTimeout> | undefined;

    const poll = async (ticket: string, pollToken: string) => {
      if (cancelled) {
        return;
      }
      try {
        const result = await authClient.qrStatus(ticket, pollToken);
        if (cancelled) {
          return;
        }
        if ('session' in result && result.session) {
          setQrState('AUTHORIZED');
          if (!finishLoginRef.current(result.session)) {
            setCompleted(result.session);
          }
          return;
        }
        setQrState(result.status ?? 'PENDING');
        setQrMessage(result.message ?? '');
        if (QR_FAILED_STATES.includes(result.status ?? '')) {
          return;
        }
        timer = setTimeout(() => void poll(ticket, pollToken), 2000);
      } catch (qrError) {
        if (cancelled) {
          return;
        }
        setQrState('FAILED');
        setQrMessage(describeError(qrError, i18n.t('login.qrFailed')));
      }
    };

    const start = async () => {
      setQrState('LOADING');
      setQrMessage('');
      setQrImage('');
      try {
        const ticket = await authClient.qrTicket();
        if (cancelled) {
          return;
        }
        if (!ticket.ticket || !ticket.pollToken || !ticket.scanUrl) {
          throw new Error(i18n.t('login.qrFailed'));
        }
        const image = await QRCode.toDataURL(ticket.scanUrl, { margin: 1, width: 192 });
        if (cancelled) {
          return;
        }
        setQrImage(image);
        setQrState('PENDING');
        void poll(ticket.ticket, ticket.pollToken);
      } catch (qrError) {
        if (cancelled) {
          return;
        }
        setQrState('UNAVAILABLE');
        setQrMessage(describeError(qrError, i18n.t('login.qrFailed')));
      }
    };

    void start();
    return () => {
      cancelled = true;
      if (timer) {
        clearTimeout(timer);
      }
    };
  }, [qrNonce, qrNotice]);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) {
      return;
    }
    if (!options) {
      setError(i18n.t('login.loadFailed'));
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

  if (qrNotice === 'success') {
    return (
      <AuthShell>
        <div className="space-y-2 text-center">
          <h1 className="text-xl font-semibold">{t('login.qrSuccessTitle')}</h1>
          <p className="text-sm text-muted-foreground">{t('login.qrSuccessHint')}</p>
        </div>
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

  const qrNoticeMessage =
    qrNotice === 'unbound'
      ? t('login.qrUnbound')
      : qrNotice === 'unavailable'
        ? t('login.qrUnavailable')
        : '';

  return (
    <AuthShell institution={options?.inst}>
      <div className="space-y-5">
        <div className="space-y-1">
          <h1 className="text-xl font-semibold">{t('login.title')}</h1>
          <p className="text-sm text-muted-foreground">{t('login.subtitle')}</p>
        </div>

        <ErrorAlert message={qrNoticeMessage} />
        {loadError ? (
          <div className="space-y-2">
            <ErrorAlert message={loadError} />
            <Button
              type="button"
              variant="outline"
              size="sm"
              className="w-full"
              onClick={() => void loadOptions()}
            >
              {t('common.retry')}
            </Button>
          </div>
        ) : null}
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

        {!qrNotice ? (
          <div className="space-y-3 border-t pt-5 text-center">
            <p className="text-xs uppercase tracking-wide text-muted-foreground">{t('login.or')}</p>
            <h2 className="text-sm font-medium">{t('login.qrTitle')}</h2>
            {QR_FAILED_STATES.includes(qrState) ? (
              <div className="space-y-3 rounded-lg border border-dashed bg-muted/30 px-4 py-5">
                <p className="text-sm text-muted-foreground">
                  {qrStatusText(qrState, qrMessage, t)}
                </p>
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => setQrNonce((value) => value + 1)}
                >
                  {t('login.qrRefresh')}
                </Button>
              </div>
            ) : (
              <div className="space-y-3">
                {qrImage ? (
                  <img
                    src={qrImage}
                    alt={t('login.qrTitle')}
                    className="mx-auto size-44 rounded-md border bg-white p-2"
                  />
                ) : (
                  <Skeleton className="mx-auto size-44 rounded-md" />
                )}
                <div className="space-y-1">
                  <p className="text-xs font-medium text-foreground">
                    {qrStatusText(qrState, qrMessage, t)}
                  </p>
                  <p className="text-xs text-muted-foreground">{t('login.qrHint')}</p>
                </div>
              </div>
            )}
          </div>
        ) : null}
      </div>
    </AuthShell>
  );
}
