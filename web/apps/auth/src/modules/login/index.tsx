import { useTranslation } from '@brainid/site-i18n/react';
import { Fade, PageTransition, Reveal } from '@brainid/site-motion';
import { ICON_LIST, useReducedMotion, useSystemConfig } from '@brainid/site-ui';
import { ProForm, ProFormCheckbox } from '@ant-design/pro-components';
import type { ProFormInstance } from '@ant-design/pro-components';
import { Avatar, Flex, message, Space, Spin, Tabs, Tooltip } from 'antd';
import { useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { AuthUtilities } from '../../components/auth-utilities';
import { Brand } from '../../components/brand';
import { BindIdp } from './components/bind-idp';
import { ForgetPassword } from './components/forget-password';
import { MfaChallengePanel } from './components/mfa-challenge';
import { OtpFields } from './components/otp';
import { UsernamePassword } from './components/username-password';
import { useLogin } from './hooks/use-login';
import type { LoginFormValues, LoginType } from './model';
import useStyles from './style';

export const LoginPage = (): ReactElement => {
  const t = useTranslation();
  const { styles, cx } = useStyles();
  const {
    loginSubtitle,
    loginBackground,
    footerText,
    copyright,
    showFooter
  } = useSystemConfig();
  const formRef = useRef<ProFormInstance>(undefined);
  const [loginType, setLoginType] = useState<LoginType>('account');
  const [forgetPassword, setForgetPassword] = useState(false);
  const shouldReduceMotion = Boolean(useReducedMotion());
  const {
    ready,
    idps,
    submitting,
    bindMode,
    mfaChallenge,
    cancelBind,
    submit,
    completeMfa,
    refreshMfaChallenge,
    openIdp
  } = useLogin({
    onCodeRejected: () => {
      if (loginType === 'otp') {
        formRef.current?.setFields([
          { name: 'code', errors: [t('pages.login.captcha.mistake')] }
        ]);
        return;
      }
      message.error(t('pages.login.captcha.mistake'));
    }
  });

  const showIntro = ready && !mfaChallenge && !bindMode && !forgetPassword;
  const panelKey = !ready
    ? 'loading'
    : mfaChallenge
      ? 'mfa'
      : bindMode
        ? 'bind'
        : forgetPassword
          ? 'forget'
          : 'form';
  const heroTitle = loginSubtitle || t('pages.login.hero.title');
  const backgroundClass =
    loginBackground === 'warm'
      ? styles.visualWarm
      : loginBackground === 'ocean'
        ? styles.visualOcean
        : loginBackground === 'forest'
          ? styles.visualForest
          : loginBackground === 'night'
            ? styles.visualNight
            : undefined;
  const hasPresetBackground = Boolean(backgroundClass);
  const showFooterContent = showFooter && Boolean(footerText || copyright);

  return (
    <div className={styles.page}>
      <main className={styles.shell}>
        <header className={styles.topbar}>
          <Brand className={styles.brand} />
          <AuthUtilities />
        </header>
        <section
          className={cx(
            styles.visual,
            hasPresetBackground && [styles.visualCustom, backgroundClass]
          )}
          aria-labelledby="login-hero-title"
        >
          {!hasPresetBackground && (
            <>
              <video
                aria-hidden="true"
                autoPlay={!shouldReduceMotion}
                className={styles.video}
                loop={!shouldReduceMotion}
                muted
                playsInline
                poster="/ui-assets/login-visual-poster.jpg"
                preload="auto"
                src="/ui-assets/login-visual.mp4"
              />
              <img
                alt=""
                aria-hidden="true"
                className={styles.poster}
                src="/ui-assets/login-visual-poster.jpg"
              />
            </>
          )}
          <Reveal delay={0.06}>
            <h1 className={styles.heroTitle} id="login-hero-title">
              {heroTitle}
            </h1>
          </Reveal>
        </section>
        <section className={styles.authPanel}>
          <Reveal className={styles.card} delay={0.04}>
            <Fade show={showIntro} className={styles.intro}>
              <h2 className={styles.introTitle}>{t('pages.login.welcome.title')}</h2>
              <p className={styles.introDescription}>
                {t('pages.login.welcome.description')}
              </p>
            </Fade>
            <PageTransition className={styles.main} transitionKey={panelKey}>
              {!ready ? (
                <div className={styles.loading}>
                  <Spin size="large" />
                </div>
              ) : mfaChallenge ? (
                <MfaChallengePanel challenge={mfaChallenge} onVerified={completeMfa} />
              ) : bindMode ? (
                <BindIdp onBack={cancelBind} onRequireMfa={refreshMfaChallenge} />
              ) : forgetPassword ? (
                <ForgetPassword onClose={() => setForgetPassword(false)} />
              ) : (
                <>
                  <ProForm<LoginFormValues>
                    formRef={formRef}
                    initialValues={{ 'remember-me': false }}
                    autoComplete="off"
                    submitter={{
                      searchConfig: { submitText: t('pages.login.submit') },
                      resetButtonProps: { style: { display: 'none' } },
                      submitButtonProps: {
                        loading: submitting,
                        size: 'large',
                        style: { width: '100%' }
                      }
                    }}
                    onFinish={(values) => {
                      void submit(loginType, values);
                    }}
                  >
                    <Tabs
                      activeKey={loginType}
                      destroyOnHidden
                      onChange={(key) => setLoginType(key as LoginType)}
                      items={[
                        {
                          key: 'account',
                          label: t('pages.login.account-login.tab'),
                          children: <UsernamePassword />
                        },
                        {
                          key: 'otp',
                          label: t('pages.login.phone-login.tab'),
                          children: <OtpFields />
                        }
                      ]}
                    />
                    <Flex justify="space-between" align="center" style={{ marginBottom: 24 }}>
                      <ProFormCheckbox noStyle name="remember-me">
                        {t('pages.login.remember-me')}
                      </ProFormCheckbox>
                      <a
                        href="#forgot-password"
                        onClick={(event) => {
                          event.preventDefault();
                          setForgetPassword(true);
                        }}
                      >
                        {t('pages.login.forgot-password')}
                      </a>
                    </Flex>
                  </ProForm>
                  {idps.length > 0 && (
                    <>
                      <div className={styles.other}>{t('pages.login.login-with')}</div>
                      <Space className={styles.otherContent} align="center">
                        {idps.map((idp) => (
                          <Tooltip key={idp.code} title={idp.name} placement="top">
                            <a
                              href="#identity-provider"
                              aria-label={idp.name}
                              style={{ display: 'block' }}
                              onClick={(event) => {
                                event.preventDefault();
                                openIdp(idp);
                              }}
                            >
                              <Avatar
                                className={styles.otherAvatar}
                                size={50}
                                src={idp.type ? ICON_LIST[idp.type] : undefined}
                              />
                            </a>
                          </Tooltip>
                        ))}
                      </Space>
                    </>
                  )}
                </>
              )}
            </PageTransition>
          </Reveal>
        </section>
      </main>
      {showFooterContent && (
        <footer className={styles.footer}>
          {footerText && <span>{footerText}</span>}
          {copyright && <span>{copyright}</span>}
        </footer>
      )}
    </div>
  );
};

export default LoginPage;
