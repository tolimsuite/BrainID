import QRCode from 'qrcode';
import { useCallback, useEffect, useMemo, useRef, useState, type FormEvent } from 'react';

import { getRouteApi, useNavigate, useRouterState } from '@tanstack/react-router';

import { Loader2Icon, MessageCircleIcon } from 'lucide-react';

import type { BrainIdLoginOptions, BrainIdSession } from '@brainid/authentication';
import {
  Button,
  Checkbox,
  Field,
  FieldError,
  FieldGroup,
  FieldLabel,
  Input,
  PasswordInput,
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
import { loadLoginBranding, type LoginBranding } from '../../utils/branding';
import { authClient } from '../../utils/client';
import { useSession } from '../../context/session';
import { useFinishLogin } from '../../hooks/use-finish-login';
import { ucHomeUrl } from '../../utils/uc';
import { GsapReveal } from '../../components/gsap-reveal';
import { LoginLayout } from '../../components/login-layout';
import { i18n, useI18n } from '../../i18n';
import { describeError, localizeError } from '../../utils/errors';
import {
  magicLinkConsumeUrl,
  readMagicLinkToken,
  searchWithoutMagicToken
} from '../../utils/passwordless';
import {
  allowedRedirectOrigins,
  hasLoginRedirect,
  resolveLoginRedirect
} from '../../utils/redirect';
import { rememberSocialLoginSearch } from '../../utils/social-login';
import { AlternativeMethods } from './alternative-methods';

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
type LoginField = 'identifier' | 'password' | 'otp';
type LoginFieldError = { field: LoginField; message: string };
const TAB_ORDER: LoginTab[] = ['account', 'email', 'phone'];
const loginRouteApi = getRouteApi('/login');

const SOCIAL_PROVIDER_UI: Record<string, { nameKey: string; icon?: string }> = {
  wechatopen: { nameKey: 'login.providerWechatOpen' },
  wecom: { nameKey: 'login.providerWecom', icon: wecomIcon },
  feishu: { nameKey: 'login.providerFeishu', icon: feishuIcon },
  dingtalk: { nameKey: 'login.providerDingtalk', icon: dingtalkIcon }
};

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
  const { session, pendingMfa, setPendingMfa } = useSession();
  const finishLogin = useFinishLogin();

  const [options, setOptions] = useState<BrainIdLoginOptions | null>(null);
  const [loading, setLoading] = useState(true);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [rememberNonce, setRememberNonce] = useState(0);
  const [tab, setTab] = useState<LoginTab>('account');
  const previousTab = useRef<LoginTab>('account');
  const [password, setPassword] = useState('');
  const [otpCode, setOtpCode] = useState('');
  const [sendingCode, setSendingCode] = useState(false);
  const [socialLoading, setSocialLoading] = useState<string | null>(null);
  const [captcha, setCaptcha] = useState('');
  const [rememberMe, setRememberMe] = useState(false);
  const [captchaImage, setCaptchaImage] = useState('');
  const [captchaState, setCaptchaState] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [formError, setFormError] = useState('');
  const [optionsFailed, setOptionsFailed] = useState(false);
  const [codeCooldown, setCodeCooldown] = useState(0);
  const [fieldError, setFieldError] = useState<LoginFieldError | null>(null);
  const identifierRef = useRef<HTMLInputElement>(null);
  const passwordRef = useRef<HTMLInputElement>(null);
  const otpRef = useRef<HTMLInputElement>(null);
  const [qrNonce, setQrNonce] = useState(0);
  const [qrImage, setQrImage] = useState('');
  const [qrState, setQrState] = useState('IDLE');
  const [qrMessage, setQrMessage] = useState('');
  const { qr: qrNotice, appId, stepUpToken, stepUpTwoFactor, account } = loginRouteApi.useSearch();
  const [username, setUsername] = useState(account?.trim() ?? '');
  const searchStr = useRouterState({ select: (state) => state.location.searchStr });
  const finishLoginRef = useRef(finishLogin);
  finishLoginRef.current = finishLogin;
  const redirectResolution = useMemo(
    () => resolveLoginRedirect(searchStr, window.location.origin, allowedRedirectOrigins()),
    [searchStr]
  );
  const magicToken = useMemo(() => readMagicLinkToken(searchStr), [searchStr]);
  const magicConsumeTarget = useMemo(
    () =>
      magicToken
        ? magicLinkConsumeUrl(
            window.location.origin,
            magicToken,
            `/login${searchWithoutMagicToken(searchStr)}`
          )
        : '',
    [magicToken, searchStr]
  );
  const [branding, setBranding] = useState<LoginBranding | null>(null);

  useEffect(() => {
    if (magicConsumeTarget) {
      window.location.replace(magicConsumeTarget);
    }
  }, [magicConsumeTarget]);

  useEffect(() => {
    if (!appId) {
      setBranding(null);
      return undefined;
    }
    let cancelled = false;
    void loadLoginBranding(appId).then((value) => {
      if (!cancelled) {
        setBranding(value);
      }
    });
    return () => {
      cancelled = true;
    };
  }, [appId]);

  const phoneEnabled = options?.phoneLoginEnabled === true;
  const qrEnabled = options?.qrEnabled === true;
  const availableTabs = TAB_ORDER.filter((mode) => mode !== 'phone' || phoneEnabled);
  const socialButtons = Array.from(
    new Set(
      (options?.socialProviders ?? [])
        .map((provider) => provider.trim().toLowerCase())
        .filter((provider) => provider in SOCIAL_PROVIDER_UI)
    )
  ).map((provider) => ({ provider, ...SOCIAL_PROVIDER_UI[provider] }));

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
    setOptionsFailed(false);
    try {
      const next = await authClient.loginOptions();
      setOptions(next);
      setCaptchaState(next.state ?? '');
      await loadCaptcha(next);
    } catch (optionsError) {
      setOptionsFailed(true);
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
    if (options && !availableTabs.includes(tab)) {
      previousTab.current = tab;
      setTab(availableTabs[0] ?? 'account');
    }
  }, [availableTabs, options, tab]);

  useEffect(() => {
    if (codeCooldown <= 0) {
      return;
    }
    const timer = window.setTimeout(() => setCodeCooldown((value) => value - 1), 1000);
    return () => window.clearTimeout(timer);
  }, [codeCooldown]);

  useEffect(() => {
    if (!stepUpToken || session || pendingMfa) {
      return;
    }
    const twoFactor = Number(stepUpTwoFactor);
    if (!Number.isInteger(twoFactor) || twoFactor <= 0) {
      return;
    }
    setPendingMfa({ token: stepUpToken, twoFactor, rememberMe: false });
    void navigate({ to: '/login/mfa', search: true, replace: true });
  }, [navigate, pendingMfa, session, setPendingMfa, stepUpToken, stepUpTwoFactor]);

  useEffect(() => {
    if (session || pendingMfa || qrNotice || stepUpToken) {
      return;
    }
    let cancelled = false;
    const restoreRemembered = () => {
      if (!hasLoginRedirect(searchStr)) {
        return;
      }
      void authClient
        .rememberMe()
        .then((restored) => {
          if (!cancelled && restored) {
            finishLoginRef.current(restored);
          }
        })
        .catch((rememberError) => {
          if (cancelled) {
            return;
          }
          toast.error(describeError(rememberError, i18n.t('login.rememberFailed')), {
            id: 'login-remember',
            duration: 8000,
            action: {
              label: i18n.t('common.retry'),
              onClick: () => {
                toast.dismiss('login-remember');
                setRememberNonce((value) => value + 1);
              }
            }
          });
        });
    };
    void authClient
      .currentSession()
      .then((existing) => {
        if (cancelled) {
          return;
        }
        if (existing) {
          if ((existing.twoFactor ?? 0) > 0) {
            setPendingMfa({
              token: existing.accessToken,
              twoFactor: existing.twoFactor ?? 0,
              rememberMe: false
            });
            void navigate({ to: '/login/mfa', search: true, replace: true });
            return;
          }
          finishLoginRef.current(existing);
          return;
        }
        restoreRemembered();
      })
      .catch(() => {
        if (!cancelled) {
          restoreRemembered();
        }
      });
    return () => {
      cancelled = true;
    };
  }, [
    navigate,
    pendingMfa,
    qrNotice,
    rememberNonce,
    searchStr,
    session,
    setPendingMfa,
    stepUpToken
  ]);

  useEffect(() => {
    if (pendingMfa && !session) {
      void navigate({ to: '/login/mfa', search: true, replace: true });
    }
  }, [navigate, pendingMfa, session]);

  useEffect(() => {
    if (qrNotice === 'unbound') {
      toast.error(i18n.t('login.qrUnbound'), { id: 'qr-notice', duration: 8000 });
    }
    if (qrNotice === 'unavailable') {
      toast.error(i18n.t('login.qrUnavailable'), { id: 'qr-notice', duration: 8000 });
    }
  }, [qrNotice]);

  useEffect(() => {
    if (qrNotice || !qrEnabled) {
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
  }, [qrEnabled, qrNonce, qrNotice]);

  function handleTabChange(value: string | null) {
    if (!value || (value === 'phone' && !phoneEnabled)) {
      return;
    }
    previousTab.current = tab;
    setTab(value as LoginTab);
    setPassword('');
    setOtpCode('');
    setCaptcha('');
    setFieldError(null);
    setFormError('');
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
    if (!options || !phoneEnabled || sendingCode || codeCooldown > 0) {
      return;
    }
    const message = identifierError();
    if (message) {
      setFieldError({ field: 'identifier', message });
      identifierRef.current?.focus();
      toast.error(message, { id: 'login-input' });
      return;
    }
    setSendingCode(true);
    setFieldError(null);
    try {
      await authClient.sendMobileCode(username.trim(), options.state ?? '');
      setCodeCooldown(60);
      toast.success(i18n.t('login.codeSent'), { id: 'login-code' });
    } catch (codeError) {
      toast.error(localizeError(codeError, i18n.t('login.codeFailed'), (key) => i18n.t(key)), {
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
    if (redirectResolution.status === 'untrusted') {
      void navigate({
        to: '/error',
        search: {
          code: '400',
          message: t('login.untrustedRedirect'),
          reason: 'untrustedRedirect'
        },
        replace: true
      });
      return;
    }
    if (!options) {
      toast.error(i18n.t('login.loadFailed'), { id: 'login-submit' });
      return;
    }
    if (tab === 'phone' && !phoneEnabled) {
      setTab('account');
      return;
    }
    const message = identifierError();
    if (message) {
      setFieldError({ field: 'identifier', message });
      identifierRef.current?.focus();
      toast.error(message, { id: 'login-input' });
      return;
    }
    if (tab === 'phone' && !otpCode.trim()) {
      const otpMessage = i18n.t('login.codeRequired');
      setFieldError({ field: 'otp', message: otpMessage });
      otpRef.current?.focus();
      toast.error(otpMessage, { id: 'login-input' });
      return;
    }
    if (tab !== 'phone' && !password) {
      const passwordMessage = i18n.t('login.passwordRequired');
      setFieldError({ field: 'password', message: passwordMessage });
      passwordRef.current?.focus();
      toast.error(passwordMessage, { id: 'login-input' });
      return;
    }
    setFieldError(null);
    setFormError('');

    setSubmitting(true);

    try {
      const session =
        tab === 'phone'
          ? await authClient.signIn({
              authType: 'mobile',
              mobile: username.trim(),
              otpCaptcha: otpCode.trim(),
              state: options.state,
              remeberMe: rememberMe ? 'true' : undefined
            })
          : await authClient.signIn({
              authType: 'normal',
              username: username.trim(),
              password,
              state: captchaState || options.state,
              captcha: captchaEnabled(options) ? captcha.trim() : undefined,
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
      const message = localizeError(signInError, t('login.failed'), t);
      setFormError(message);
      toast.error(message, { id: 'login-submit', duration: 8000 });
      if (tab !== 'phone') {
        setCaptcha('');
        void loadCaptcha(options);
      }
    } finally {
      setSubmitting(false);
    }
  }

  function handleAlternativeLogin(next: BrainIdSession) {
    if ((next.twoFactor ?? 0) > 0) {
      setPendingMfa({
        token: next.accessToken,
        twoFactor: next.twoFactor ?? 0,
        rememberMe: false
      });
      void navigate({ to: '/login/mfa', search: true });
      return;
    }
    void finishLogin(next);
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
        {formError ? (
          <div
            role="alert"
            className="mb-4 rounded-lg border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive"
          >
            {formError}
          </div>
        ) : null}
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
              onChange={(event) => {
                setUsername(event.target.value);
                setFormError('');
                if (fieldError?.field === 'identifier') {
                  setFieldError(null);
                }
              }}
              ref={identifierRef}
              aria-invalid={fieldError?.field === 'identifier' ? true : undefined}
              aria-describedby={
                fieldError?.field === 'identifier' ? 'login-identifier-error' : undefined
              }
              required
            />
            {fieldError?.field === 'identifier' ? (
              <FieldError id="login-identifier-error">{fieldError.message}</FieldError>
            ) : null}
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
                  onChange={(event) => {
                    setOtpCode(event.target.value);
                    setFormError('');
                    if (fieldError?.field === 'otp') {
                      setFieldError(null);
                    }
                  }}
                  maxLength={6}
                  ref={otpRef}
                  aria-invalid={fieldError?.field === 'otp' ? true : undefined}
                  aria-describedby={fieldError?.field === 'otp' ? 'login-otp-error' : undefined}
                  required
                />
                <Button
                  type="button"
                  variant="outline"
                  className="shrink-0"
                  disabled={sendingCode || codeCooldown > 0}
                  onClick={() => void sendMobileCode()}
                >
                  {sendingCode
                    ? t('common.loading')
                    : codeCooldown > 0
                      ? t('login.resendIn', { seconds: codeCooldown })
                      : t('login.getCode')}
                </Button>
              </div>
              {fieldError?.field === 'otp' ? (
                <FieldError id="login-otp-error">{fieldError.message}</FieldError>
              ) : null}
            </Field>
          ) : (
            <Field>
              <div className="flex items-center justify-between">
                <FieldLabel htmlFor="password">{t('login.password')}</FieldLabel>
                <a
                  href={`${ucHomeUrl()}forgot-password`}
                  className="text-xs text-muted-foreground underline-offset-4 transition-colors duration-[var(--motion-duration-fast)] hover:text-brand hover:underline"
                >
                  {t('login.forgotPassword')}
                </a>
              </div>
              <PasswordInput
                id="password"
                name="password"
                autoComplete="current-password"
                className={inputClass}
                showPasswordLabel={t('login.showPassword')}
                hidePasswordLabel={t('login.hidePassword')}
                value={password}
                onChange={(event) => {
                  setPassword(event.target.value);
                  setFormError('');
                  if (fieldError?.field === 'password') {
                    setFieldError(null);
                  }
                }}
                ref={passwordRef}
                aria-invalid={fieldError?.field === 'password' ? true : undefined}
                aria-describedby={
                  fieldError?.field === 'password' ? 'login-password-error' : undefined
                }
                required
              />
              {fieldError?.field === 'password' ? (
                <FieldError id="login-password-error">{fieldError.message}</FieldError>
              ) : null}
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
                <Button
                  type="button"
                  variant="outline"
                  className="h-9 w-24 shrink-0 overflow-hidden p-0"
                  aria-label={t('login.captchaRefresh')}
                  title={t('login.captchaRefresh')}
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
                </Button>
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
              variant="brand"
              className="w-full"
              disabled={submitting}
            >
              {submitting ? t('login.submitting') : t('login.submit')}
            </Button>
          </Field>
        </FieldGroup>
      </form>
    );
  }

  if (magicToken) {
    return (
      <LoginLayout branding={branding}>
        <div className="flex flex-col items-center gap-3 p-8 text-center">
          <Loader2Icon className="size-6 animate-spin text-muted-foreground" aria-hidden />
          <h1 className="text-xl font-semibold">{t('login.magicTokenTitle')}</h1>
          <p className="text-sm text-muted-foreground">{t('login.magicTokenHint')}</p>
          <Button
            type="button"
            variant="outline"
            onClick={() => window.location.assign(magicConsumeTarget)}
          >
            {t('login.magicTokenContinue')}
          </Button>
        </div>
      </LoginLayout>
    );
  }

  if (qrNotice === 'success') {
    return (
      <LoginLayout branding={branding}>
        <div className="space-y-2 p-8 text-center">
          <h1 className="text-xl font-semibold">{t('login.qrSuccessTitle')}</h1>
          <p className="text-sm text-muted-foreground">{t('login.qrSuccessHint')}</p>
        </div>
      </LoginLayout>
    );
  }

  if (loading) {
    return (
      <LoginLayout institution={options?.inst} branding={branding}>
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

  const providerButtons = socialButtons.length > 0 && (
    <div className="flex justify-center gap-2">
      {socialButtons.map((item) => {
        const name = t(item.nameKey);
        return (
          <Button
            key={item.provider}
            type="button"
            variant="outline"
            size="icon-lg"
            aria-label={name}
            title={name}
            disabled={socialLoading !== null}
            onClick={() => void handleSocialLogin(item.provider)}
            className="size-10 rounded-xl"
          >
            {socialLoading === item.provider ? (
              <Loader2Icon className="size-4 animate-spin text-muted-foreground" />
            ) : item.icon ? (
              <img src={item.icon} alt="" className="size-6" />
            ) : (
              <MessageCircleIcon className="size-5 text-muted-foreground" aria-hidden />
            )}
          </Button>
        );
      })}
    </div>
  );

  const mobileProviderPanel = qrEnabled && socialButtons.length > 0 && (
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
      <p className="text-xs text-muted-foreground">{t('login.qrHint')}</p>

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
              variant="brand"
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

      {socialButtons.length > 0 ? (
        <div className="w-full space-y-3 border-t pt-3">
          <p className="text-xs font-medium text-foreground">{t('login.otherMethods')}</p>
          {providerButtons}
        </div>
      ) : null}
    </div>
  );

  return (
    <LoginLayout institution={options?.inst} branding={branding} footer={mobileProviderPanel}>
      <div className="p-8">
        <div className="space-y-1">
          <h1 className="text-2xl font-bold">{cardTitle}</h1>
          <p className="text-sm text-muted-foreground">{t('login.subtitle')}</p>
          {options?.mfaEnabled === false ? (
            <p className="rounded-md bg-warning/10 px-2 py-1 text-xs text-warning-foreground dark:text-warning">
              {t('login.mfaDisabled')}
            </p>
          ) : null}
        </div>

        {optionsFailed ? (
          <div
            role="alert"
            className="mt-4 flex flex-col gap-2 rounded-lg border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive sm:flex-row sm:items-center sm:justify-between"
          >
            <span>{t('login.loadFailed')}</span>
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={() => setReloadNonce((value) => value + 1)}
            >
              {t('common.retry')}
            </Button>
          </div>
        ) : null}

        {redirectResolution.status === 'untrusted' ? (
          <div
            role="alert"
            className="mt-4 rounded-lg border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive"
          >
            {t('login.untrustedRedirect')}
          </div>
        ) : null}

        <div className={qrEnabled ? 'mt-6 grid gap-8 md:grid-cols-[200px_1fr]' : 'mt-6 grid gap-8'}>
          {qrEnabled ? <div className="hidden md:block">{qrPanel}</div> : null}

          <div className={qrEnabled ? 'md:border-l md:pl-8' : undefined}>
            <AlternativeMethods onLogin={handleAlternativeLogin}>
              <Tabs value={tab} onValueChange={handleTabChange} className="w-full">
                <TabsList className="w-full">
                  {availableTabs.map((mode) => (
                    <TabsTrigger key={mode} value={mode}>
                      {mode === 'account'
                        ? t('login.tabAccount')
                        : mode === 'email'
                          ? t('login.tabEmail')
                          : t('login.tabPhone')}
                    </TabsTrigger>
                  ))}
                </TabsList>

                {availableTabs.map((mode) => {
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
            </AlternativeMethods>

            {!qrEnabled && socialButtons.length > 0 ? (
              <div className="mt-6">
                <div className="flex items-center gap-3">
                  <span className="h-px flex-1 bg-border" />
                  <span className="text-xs font-medium text-muted-foreground">
                    {t('login.otherMethods')}
                  </span>
                  <span className="h-px flex-1 bg-border" />
                </div>
                <div className="mt-4">{providerButtons}</div>
              </div>
            ) : null}
          </div>
        </div>
      </div>
    </LoginLayout>
  );
}
