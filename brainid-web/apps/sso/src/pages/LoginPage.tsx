import QRCode from 'qrcode';
import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react';

import { useLocation, useNavigate } from 'react-router';

import type { BrainIdLoginOptions, BrainIdSession } from '@brainid/authentication';
import {
  Button,
  Checkbox,
  Field,
  FieldDescription,
  FieldGroup,
  FieldLabel,
  FieldSeparator,
  Input,
  Skeleton,
  toast
} from '@brainid/share-ui';

import { authClient } from '../auth/client';
import { useSession } from '../auth/session';
import { useFinishLogin } from '../auth/use-finish-login';
import { LoginLayout } from '../components/login-layout';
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
  const [reloadNonce, setReloadNonce] = useState(0);
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [captcha, setCaptcha] = useState('');
  const [rememberMe, setRememberMe] = useState(false);
  const [captchaImage, setCaptchaImage] = useState('');
  const [captchaState, setCaptchaState] = useState('');
  const [submitting, setSubmitting] = useState(false);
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
      toast.error(describeError(captchaError, i18n.t('login.captchaFailed')), {
        id: 'login-captcha'
      });
    }
  }, []);

  const loadOptions = useCallback(async () => {
    setLoading(true);
    try {
      const next = await authClient.loginOptions();
      setOptions(next);
      setCaptchaState(next.state ?? '');
      await loadCaptcha(next);
    } catch (optionsError) {
      const title = i18n.t('login.loadFailed');
      const description = describeError(optionsError, title);
      toast.error(title, {
        id: 'login-options',
        description: description === title ? undefined : description,
        duration: 8000,
        action: {
          label: i18n.t('common.retry'),
          onClick: () => {
            toast.dismiss('login-options');
            setReloadNonce((value) => value + 1);
          }
        }
      });
    } finally {
      setLoading(false);
    }
  }, [loadCaptcha]);

  useEffect(() => {
    void loadOptions();
  }, [loadOptions, reloadNonce]);

  useEffect(() => {
    if (qrNotice === 'unbound') {
      toast.error(i18n.t('login.qrUnbound'), { id: 'qr-notice', duration: 8000 });
    }
    if (qrNotice === 'unavailable') {
      toast.error(i18n.t('login.qrUnavailable'), { id: 'qr-notice', duration: 8000 });
    }
  }, [qrNotice]);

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
      toast.error(i18n.t('login.loadFailed'), { id: 'login-submit' });
      return;
    }

    setSubmitting(true);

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
      toast.error(describeError(signInError, t('login.failed')), { id: 'login-submit' });
      setCaptcha('');
      void loadCaptcha(options);
    } finally {
      setSubmitting(false);
    }
  }

  const qrFailed = QR_FAILED_STATES.includes(qrState);
  const qrPanel = (
    <div className="flex w-full flex-col items-center gap-4 text-center">
      <div className="space-y-1">
        <h2 className="text-lg font-semibold">{t('login.qrTitle')}</h2>
        <p className="text-xs text-muted-foreground">{t('login.qrHint')}</p>
      </div>
      {qrFailed ? (
        <div className="flex w-full flex-col items-center gap-3 rounded-lg border border-dashed bg-background/60 px-4 py-6">
          <p className="text-sm text-muted-foreground">{qrStatusText(qrState, qrMessage, t)}</p>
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
              className="mx-auto size-48 rounded-lg border bg-white p-2 shadow-sm"
            />
          ) : (
            <Skeleton className="mx-auto size-48 rounded-lg" />
          )}
          <p className="text-sm font-medium">{qrStatusText(qrState, qrMessage, t)}</p>
        </div>
      )}
    </div>
  );

  if (completed) {
    return (
      <LoginLayout institution={options?.inst}>
        <LoginSuccess session={completed} />
      </LoginLayout>
    );
  }

  if (qrNotice === 'success') {
    return (
      <LoginLayout>
        <div className="space-y-2 text-center">
          <h1 className="text-xl font-semibold">{t('login.qrSuccessTitle')}</h1>
          <p className="text-sm text-muted-foreground">{t('login.qrSuccessHint')}</p>
        </div>
      </LoginLayout>
    );
  }

  if (loading) {
    return (
      <LoginLayout institution={options?.inst} aside={qrPanel}>
        <div className="space-y-4">
          <p className="text-sm text-muted-foreground">{t('login.loading')}</p>
          <Skeleton className="h-9 w-full" />
          <Skeleton className="h-9 w-full" />
          <Skeleton className="h-9 w-full" />
        </div>
      </LoginLayout>
    );
  }

  return (
    <LoginLayout institution={options?.inst} aside={qrNotice ? undefined : qrPanel}>
      <div className="space-y-6">
        <div className="flex flex-col items-center gap-2 text-center md:items-start md:text-left">
          <h1 className="text-2xl font-bold">{t('login.title')}</h1>
          <p className="text-balance text-sm text-muted-foreground">{t('login.subtitle')}</p>
        </div>

        <form onSubmit={handleSubmit}>
          <FieldGroup>
            <Field>
              <FieldLabel htmlFor="username">{t('login.username')}</FieldLabel>
              <Input
                id="username"
                name="username"
                autoComplete="username"
                value={username}
                onChange={(event) => setUsername(event.target.value)}
                required
              />
            </Field>

            <Field>
              <FieldLabel htmlFor="password">{t('login.password')}</FieldLabel>
              <Input
                id="password"
                name="password"
                type="password"
                autoComplete="current-password"
                value={password}
                onChange={(event) => setPassword(event.target.value)}
                required
              />
            </Field>

            {captchaEnabled(options) ? (
              <Field>
                <FieldLabel htmlFor="captcha">{t('login.captcha')}</FieldLabel>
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
              </Field>
            ) : null}

            <Field className="flex-row items-center gap-2">
              <Checkbox
                id="rememberMe"
                checked={rememberMe}
                onCheckedChange={(value) => setRememberMe(value === true)}
              />
              <FieldLabel htmlFor="rememberMe">{t('login.rememberMe')}</FieldLabel>
            </Field>

            <Field>
              <Button type="submit" className="w-full" disabled={submitting}>
                {submitting ? t('login.submitting') : t('login.submit')}
              </Button>
            </Field>

            {!qrNotice ? (
              <>
                <FieldSeparator>{t('login.orQr')}</FieldSeparator>
                <FieldDescription className="text-center md:hidden">
                  {t('login.qrDesktopHint')}
                </FieldDescription>
              </>
            ) : null}
          </FieldGroup>
        </form>
      </div>
    </LoginLayout>
  );
}
