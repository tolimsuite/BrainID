import { useCallback, useEffect, useMemo, useState } from 'react';

import { getRouteApi, useNavigate, useRouterState } from '@tanstack/react-router';

import type { BrainIdSession } from '@brainid/authentication';
import { Button, Tabs, TabsContent, TabsList, TabsTrigger, toast } from '@brainid/share-ui';

import { GsapReveal } from '../../components/gsap-reveal';
import { LoginLayout } from '../../components/login-layout';
import { useSession } from '../../context/session';
import { useFinishLogin } from '../../hooks/use-finish-login';
import { i18n, useI18n } from '../../i18n';
import { authClient } from '../../utils/client';
import { describeError } from '../../utils/errors';
import {
  magicLinkConsumeUrl,
  readMagicLinkToken,
  searchWithoutMagicToken
} from '../../utils/passwordless';
import { allowedRedirectOrigins, resolveLoginRedirect } from '../../utils/redirect';
import { rememberSocialLoginSearch } from '../../utils/social-login';
import { AlternativeMethods } from './components/alternative-methods';
import { LoginForm } from './components/login-form';
import {
  LoginLoadingFallback,
  MagicTokenFallback,
  QrSuccessFallback
} from './components/login-fallbacks';
import { socialProviders, TAB_ORDER } from './model';
import { ProviderButtons } from './components/provider-buttons';
import { QrPanel } from './components/qr-panel';
import { useLoginBranding } from './hooks/use-login-branding';
import { useLoginForm } from './hooks/use-login-form';
import { useLoginOptions } from './hooks/use-login-options';
import { useQrLogin } from './hooks/use-qr-login';
import { useSessionRestore } from './hooks/use-session-restore';

const loginRouteApi = getRouteApi('/login');

export function LoginPage() {
  const { t } = useI18n();
  const navigate = useNavigate();
  const { setPendingMfa } = useSession();
  const finishLogin = useFinishLogin();
  const { qr: qrNotice, appId, stepUpToken, stepUpTwoFactor, account } = loginRouteApi.useSearch();
  const searchStr = useRouterState({ select: (state) => state.location.searchStr });
  const branding = useLoginBranding(appId);
  const {
    options,
    loading,
    optionsFailed,
    captchaImage,
    captchaState,
    loadCaptcha,
    retry: reloadOptions
  } = useLoginOptions();
  const [socialLoading, setSocialLoading] = useState<string | null>(null);

  const redirectResolution = useMemo(
    () => resolveLoginRedirect(searchStr, window.location.origin, allowedRedirectOrigins()),
    [searchStr]
  );
  const redirectBlocked = redirectResolution.status === 'untrusted';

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

  useEffect(() => {
    if (magicConsumeTarget) {
      window.location.replace(magicConsumeTarget);
    }
  }, [magicConsumeTarget]);

  const handleLogin = useCallback(
    (session: BrainIdSession, rememberMe: boolean) => {
      if ((session.twoFactor ?? 0) > 0) {
        setPendingMfa({
          token: session.accessToken,
          twoFactor: session.twoFactor ?? 0,
          rememberMe
        });
        void navigate({ to: '/login/mfa', search: true });
        return;
      }
      void finishLogin(session);
    },
    [finishLogin, navigate, setPendingMfa]
  );

  useSessionRestore({
    searchStr,
    blocked: Boolean(qrNotice) || Boolean(stepUpToken),
    stepUpToken,
    stepUpTwoFactor
  });

  const qrEnabled = options?.qrEnabled === true;
  const qr = useQrLogin({
    enabled: qrEnabled,
    notice: qrNotice,
    onSession: (session) => void finishLogin(session)
  });

  const form = useLoginForm({
    options,
    captchaState,
    initialUsername: account?.trim() ?? '',
    redirectBlocked,
    onUntrustedRedirect: () => {
      void navigate({
        to: '/error',
        search: {
          code: '400',
          message: t('login.untrustedRedirect'),
          reason: 'untrustedRedirect'
        },
        replace: true
      });
    },
    onRefreshCaptcha: () => void loadCaptcha(options),
    onLogin: handleLogin
  });

  const socialButtons = useMemo(() => socialProviders(options), [options]);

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

  if (magicToken) {
    return <MagicTokenFallback branding={branding} consumeTarget={magicConsumeTarget} />;
  }

  if (qrNotice === 'success') {
    return <QrSuccessFallback branding={branding} />;
  }

  if (loading) {
    return <LoginLoadingFallback institution={options?.inst} branding={branding} />;
  }

  const orgName = options?.inst?.frontTitle || options?.inst?.name || options?.inst?.fullName || '';
  const cardTitle = orgName ? t('login.welcome', { name: orgName }) : t('login.title');

  const providerButtons =
    socialButtons.length > 0 ? (
      <ProviderButtons
        buttons={socialButtons}
        loading={socialLoading}
        onSelect={(provider) => void handleSocialLogin(provider)}
      />
    ) : null;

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
    <QrPanel
      image={qr.image}
      state={qr.state}
      message={qr.message}
      failed={qr.failed}
      onRefresh={qr.refresh}
    >
      {socialButtons.length > 0 ? (
        <div className="w-full space-y-3 border-t pt-3">
          <p className="text-xs font-medium text-foreground">{t('login.otherMethods')}</p>
          {providerButtons}
        </div>
      ) : null}
    </QrPanel>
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
            <Button type="button" variant="outline" size="sm" onClick={reloadOptions}>
              {t('common.retry')}
            </Button>
          </div>
        ) : null}

        {redirectBlocked ? (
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
            <AlternativeMethods onLogin={(session) => handleLogin(session, false)}>
              <Tabs value={form.tab} onValueChange={form.handleTabChange} className="w-full">
                <TabsList className="w-full">
                  {form.availableTabs.map((mode) => (
                    <TabsTrigger key={mode} value={mode}>
                      {mode === 'account'
                        ? t('login.tabAccount')
                        : mode === 'email'
                          ? t('login.tabEmail')
                          : t('login.tabPhone')}
                    </TabsTrigger>
                  ))}
                </TabsList>

                {form.availableTabs.map((mode) => {
                  const direction =
                    TAB_ORDER.indexOf(mode) >= TAB_ORDER.indexOf(form.previousTab.current) ? 1 : -1;
                  return (
                    <TabsContent key={mode} value={mode} className="mt-4">
                      <GsapReveal from={{ opacity: 0, x: direction * 16 }}>
                        <LoginForm
                          mode={mode}
                          options={options}
                          form={form}
                          captchaImage={captchaImage}
                          onRefreshCaptcha={() => void loadCaptcha(options)}
                        />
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
