import QRCode from 'qrcode';
import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react';

import { getRouteApi, Link, useNavigate } from '@tanstack/react-router';

import { Loader2Icon } from 'lucide-react';

import type { BrainIdLoginOptions } from '@brainid/authentication';
import {
  Button,
  Checkbox,
  Field,
  FieldGroup,
  FieldLabel,
  Input,
  Skeleton,
  Tabs,
  TabsContent,
  TabsList,
  TabsTrigger,
  toast
} from '@brainid/share-ui';

import dingtalkIcon from '../../assets/providers/dingtalk.svg';
import feishuIcon from '../../assets/providers/feishu.svg';
import wecomIcon from '../../assets/providers/wecom.svg';
import { authClient } from '../../utils/client';
import { useSession } from '../../context/session';
import { useFinishLogin } from '../../hooks/use-finish-login';
import { GsapReveal } from '../../components/gsap-reveal';
import { LoginLayout } from '../../components/login-layout';
import { i18n, useI18n } from '../../i18n';
import { describeError } from '../../utils/errors';
import { rememberSocialLoginSearch } from '../../utils/social-login';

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
type LoginTab = 'account' | 'email' | 'phone';
const TAB_ORDER: LoginTab[] = ['account', 'email', 'phone'];
const loginRouteApi = getRouteApi('/login');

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
  const { session, setPendingMfa } = useSession();
  const finishLogin = useFinishLogin();

  const [options, setOptions] = useState<BrainIdLoginOptions | null>(null);
  const [loading, setLoading] = useState(true);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [tab, setTab] = useState<LoginTab>('account');
  const previousTab = useRef<LoginTab>('account');
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [otpCode, setOtpCode] = useState('');
  const [sendingCode, setSendingCode] = useState(false);
  const [socialLoading, setSocialLoading] = useState<string | null>(null);
  const [captcha, setCaptcha] = useState('');
  const [rememberMe, setRememberMe] = useState(false);
  const [captchaImage, setCaptchaImage] = useState('');
  const [captchaState, setCaptchaState] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [qrNonce, setQrNonce] = useState(0);
  const [qrImage, setQrImage] = useState('');
  const [qrState, setQrState] = useState('IDLE');
  const [qrMessage, setQrMessage] = useState('');
  const { qr: qrNotice } = loginRouteApi.useSearch();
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
    if (session || qrNotice) {
      return;
    }
    let cancelled = false;
    void authClient.rememberMe().then((restored) => {
      if (!cancelled && restored) {
        finishLoginRef.current(restored);
      }
    });
    return () => {
      cancelled = true;
    };
  }, [qrNotice, session]);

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
          finishLoginRef.current(result.session);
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

  function handleTabChange(value: string | null) {
    if (!value) {
      return;
    }
    previousTab.current = tab;
    setTab(value as LoginTab);
    setUsername('');
    setPassword('');
    setOtpCode('');
    setCaptcha('');
  }

  function identifierError() {
    const value = username.trim();
    if (!value) {
      return tab === 'account'
        ? i18n.t('login.accountPlaceholder')
        : tab === 'email'
          ? i18n.t('login.emailPlaceholder')
          : i18n.t('login.phonePlaceholder');
    }
    if (tab === 'email' && !/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(value)) {
      return i18n.t('login.emailInvalid');
    }
    if (tab === 'phone' && !/^\+?\d{6,15}$/.test(value.replace(/\s/g, ''))) {
      return i18n.t('login.phoneInvalid');
    }
    return '';
  }

  async function handleSocialLogin(provider: string) {
    setSocialLoading(provider);
    try {
      const url = await authClient.socialAuthorize(provider);
      rememberSocialLoginSearch(window.location.search);
      window.location.assign(url);
    } catch (socialError) {
      toast.error(describeError(socialError, i18n.t('login.socialFailed')), {
        id: 'login-social'
      });
      setSocialLoading(null);
    }
  }

  async function sendMobileCode() {
    if (!options) {
      return;
    }
    setSendingCode(true);
    try {
      await authClient.sendMobileCode(username.trim(), options.state ?? '');
      toast.success(i18n.t('login.codeSent'), { id: 'login-code' });
    } catch (codeError) {
      toast.error(describeError(codeError, i18n.t('login.codeFailed')), {
        id: 'login-code'
      });
    } finally {
      setSendingCode(false);
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) {
      return;
    }
    if (!options) {
      toast.error(i18n.t('login.loadFailed'), { id: 'login-submit' });
      return;
    }
    const message = identifierError();
    if (message) {
      toast.error(message, { id: 'login-input' });
      return;
    }
    if (tab === 'phone' && !otpCode.trim()) {
      toast.error(i18n.t('login.codeRequired'), { id: 'login-input' });
      return;
    }
    if (tab !== 'phone' && !password) {
      toast.error(i18n.t('login.passwordRequired'), { id: 'login-input' });
      return;
    }

    setSubmitting(true);

    try {
      const session =
        tab === 'phone'
          ? await authClient.signIn({
              authType: 'mobile',
              mobile: username.trim(),
              otpCaptcha: otpCode,
              state: options.state,
              remeberMe: rememberMe ? 'true' : undefined
            })
          : await authClient.signIn({
              authType: 'normal',
              username: username.trim(),
              password,
              state: captchaState || options.state,
              captcha: captchaEnabled(options) ? captcha : undefined,
              remeberMe: rememberMe ? 'true' : undefined
            });

      if ((session.twoFactor ?? 0) > 0) {
        setPendingMfa({
          token: session.accessToken,
          twoFactor: session.twoFactor ?? 0,
          rememberMe
        });
        navigate({ to: '/login/mfa', search: true });
        return;
      }

      finishLogin(session);
    } catch (signInError) {
      toast.error(describeError(signInError, t('login.failed')), { id: 'login-submit' });
      if (tab !== 'phone') {
        setCaptcha('');
        void loadCaptcha(options);
      }
    } finally {
      setSubmitting(false);
    }
  }

  const qrFailed = QR_FAILED_STATES.includes(qrState);
  const orgName = options?.inst?.frontTitle || options?.inst?.name || options?.inst?.fullName || '';
  const cardTitle = orgName ? t('login.welcome', { name: orgName }) : t('login.title');
  const inputClass = 'focus-visible:border-brand focus-visible:ring-brand/30';

  function renderForm(mode: LoginTab) {
    const label =
      mode === 'account'
        ? t('login.username')
        : mode === 'email'
          ? t('login.tabEmail')
          : t('login.tabPhone');
    const placeholder =
      mode === 'account'
        ? t('login.accountPlaceholder')
        : mode === 'email'
          ? t('login.emailPlaceholder')
          : t('login.phonePlaceholder');
    const type = mode === 'email' ? 'email' : mode === 'phone' ? 'tel' : 'text';
    const autoComplete = mode === 'email' ? 'email' : mode === 'phone' ? 'tel' : 'username';

    return (
      <form noValidate onSubmit={handleSubmit}>
        <FieldGroup>
          <Field>
            <FieldLabel htmlFor="identifier">{label}</FieldLabel>
            <Input
              id="identifier"
              name="identifier"
              type={type}
              autoComplete={autoComplete}
              placeholder={placeholder}
              className={inputClass}
              value={username}
              onChange={(event) => setUsername(event.target.value)}
              required
            />
          </Field>

          {mode === 'phone' ? (
            <Field>
              <FieldLabel htmlFor="otp">{t('login.code')}</FieldLabel>
              <div className="flex items-center gap-2">
                <Input
                  id="otp"
                  name="otp"
                  inputMode="numeric"
                  autoComplete="one-time-code"
                  className={inputClass}
                  value={otpCode}
                  onChange={(event) => setOtpCode(event.target.value)}
                  required
                />
                <Button
                  type="button"
                  variant="outline"
                  className="shrink-0"
                  disabled={sendingCode}
                  onClick={() => void sendMobileCode()}
                >
                  {sendingCode ? t('common.loading') : t('login.getCode')}
                </Button>
              </div>
            </Field>
          ) : (
            <Field>
              <div className="flex items-center justify-between">
                <FieldLabel htmlFor="password">{t('login.password')}</FieldLabel>
                <Link
                  to="/login/forgot"
                  search={true}
                  className="text-xs text-muted-foreground underline-offset-4 transition-colors duration-[var(--motion-duration-fast)] hover:text-brand hover:underline"
                >
                  {t('login.forgotPassword')}
                </Link>
              </div>
              <Input
                id="password"
                name="password"
                type="password"
                autoComplete="current-password"
                className={inputClass}
                value={password}
                onChange={(event) => setPassword(event.target.value)}
                required
              />
            </Field>
          )}

          {mode !== 'phone' && captchaEnabled(options) ? (
            <Field>
              <FieldLabel htmlFor="captcha">{t('login.captcha')}</FieldLabel>
              <div className="flex items-center gap-2">
                <Input
                  id="captcha"
                  name="captcha"
                  autoComplete="off"
                  className={inputClass}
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

          <Field orientation="horizontal" className="items-center">
            <Checkbox
              id="rememberMe"
              checked={rememberMe}
              onCheckedChange={(value) => setRememberMe(value === true)}
            />
            <FieldLabel htmlFor="rememberMe">{t('login.rememberMe')}</FieldLabel>
          </Field>

          <Field>
            <Button
              type="submit"
              className="w-full bg-brand text-brand-foreground hover:bg-brand/90"
              disabled={submitting}
            >
              {submitting ? t('login.submitting') : t('login.submit')}
            </Button>
          </Field>
        </FieldGroup>
      </form>
    );
  }

  if (qrNotice === 'success') {
    return (
      <LoginLayout>
        <div className="space-y-2 p-8 text-center">
          <h1 className="text-xl font-semibold">{t('login.qrSuccessTitle')}</h1>
          <p className="text-sm text-muted-foreground">{t('login.qrSuccessHint')}</p>
        </div>
      </LoginLayout>
    );
  }

  if (loading) {
    return (
      <LoginLayout institution={options?.inst}>
        <div className="grid gap-8 p-8 md:grid-cols-[200px_1fr]">
          <Skeleton className="hidden h-72 rounded-xl md:block" />
          <div className="space-y-4">
            <p className="text-sm text-muted-foreground">{t('login.loading')}</p>
            <Skeleton className="h-9 w-full" />
            <Skeleton className="h-9 w-full" />
            <Skeleton className="h-9 w-full" />
          </div>
        </div>
      </LoginLayout>
    );
  }

  const providerButtons = (
    <div className="flex justify-center gap-2">
      {[
        { provider: 'wecom', name: t('login.providerWecom'), icon: wecomIcon },
        { provider: 'feishu', name: t('login.providerFeishu'), icon: feishuIcon },
        { provider: 'dingtalk', name: t('login.providerDingtalk'), icon: dingtalkIcon }
      ].map((item) => (
        <button
          key={item.provider}
          type="button"
          aria-label={item.name}
          title={item.name}
          disabled={socialLoading !== null}
          onClick={() => void handleSocialLogin(item.provider)}
          className="grid size-10 place-items-center rounded-xl border bg-background transition-colors duration-[var(--motion-duration-fast)] hover:bg-muted/60 disabled:opacity-50"
        >
          {socialLoading === item.provider ? (
            <Loader2Icon className="size-4 animate-spin text-muted-foreground" />
          ) : (
            <img src={item.icon} alt="" className="size-6" />
          )}
        </button>
      ))}
    </div>
  );

  const mobileProviderPanel = (
    <div className="mt-6 md:hidden">
      <div className="flex items-center gap-3">
        <span className="h-px flex-1 bg-border" />
        <span className="text-xs font-medium text-muted-foreground">{t('login.otherMethods')}</span>
        <span className="h-px flex-1 bg-border" />
      </div>
      <div className="mt-4">{providerButtons}</div>
    </div>
  );

  const qrPanel = (
    <div className="flex flex-col items-center gap-2 text-center">
      <h2 className="text-sm font-semibold">{t('login.qrTitle')}</h2>

      <div className="relative rounded-xl bg-muted p-2">
        {qrImage ? (
          <GsapReveal from={{ opacity: 0 }}>
            <img src={qrImage} alt={t('login.qrTitle')} className="size-[8.5rem]" />
          </GsapReveal>
        ) : (
          <Skeleton className="size-[8.5rem] rounded-lg" />
        )}
        {qrFailed ? (
          <GsapReveal
            className="absolute inset-0 flex flex-col items-center justify-center gap-2 rounded-xl bg-background/80 px-3 backdrop-blur-[1px]"
            from={{ opacity: 0, scale: 0.96 }}
          >
            <p className="text-xs text-muted-foreground">{qrStatusText(qrState, qrMessage, t)}</p>
            <Button
              type="button"
              size="sm"
              className="bg-brand text-brand-foreground hover:bg-brand/90"
              onClick={() => setQrNonce((value) => value + 1)}
            >
              {t('login.qrRefresh')}
            </Button>
          </GsapReveal>
        ) : null}
      </div>

      {!qrFailed ? (
        <p className="text-xs text-muted-foreground">{qrStatusText(qrState, qrMessage, t)}</p>
      ) : null}

      <div className="w-full space-y-3 border-t pt-3">
        <p className="text-xs font-medium text-foreground">{t('login.otherMethods')}</p>
        {providerButtons}
      </div>
    </div>
  );

  return (
    <LoginLayout institution={options?.inst} footer={mobileProviderPanel}>
      <div className="p-8">
        <div className="space-y-1">
          <h1 className="text-2xl font-bold">{cardTitle}</h1>
          <p className="text-sm text-muted-foreground">{t('login.subtitle')}</p>
        </div>

        <div className="mt-6 grid gap-8 md:grid-cols-[200px_1fr]">
          <div className="hidden md:block">{qrPanel}</div>

          <div className="md:border-l md:pl-8">
            <Tabs value={tab} onValueChange={handleTabChange} className="w-full">
              <TabsList className="w-full">
                <TabsTrigger value="account">{t('login.tabAccount')}</TabsTrigger>
                <TabsTrigger value="email">{t('login.tabEmail')}</TabsTrigger>
                <TabsTrigger value="phone">{t('login.tabPhone')}</TabsTrigger>
              </TabsList>

              {(['account', 'email', 'phone'] as const).map((mode) => {
                const direction =
                  TAB_ORDER.indexOf(mode) >= TAB_ORDER.indexOf(previousTab.current) ? 1 : -1;
                return (
                  <TabsContent key={mode} value={mode} className="mt-4">
                    <GsapReveal from={{ opacity: 0, x: direction * 16 }}>
                      {renderForm(mode)}
                    </GsapReveal>
                  </TabsContent>
                );
              })}
            </Tabs>
          </div>
        </div>
      </div>
    </LoginLayout>
  );
}
