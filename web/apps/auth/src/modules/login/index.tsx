import { useTranslation } from '@brainid/site-i18n/react';
import { ICON_LIST } from '@brainid/site-ui';
import { ProForm, ProFormCheckbox } from '@ant-design/pro-components';
import type { ProFormInstance } from '@ant-design/pro-components';
import { Avatar, Flex, message, Space, Spin, Tabs, Tooltip } from 'antd';
import { useRef, useState } from 'react';
import type { ReactElement } from 'react';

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
  const { styles } = useStyles();
  const formRef = useRef<ProFormInstance>(undefined);
  const [loginType, setLoginType] = useState<LoginType>('account');
  const [forgetPassword, setForgetPassword] = useState(false);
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

  return (
    <div className={styles.container}>
      <div className={styles.brand}>
        <Brand />
      </div>
      <div className={styles.card}>
        {!ready ? (
          <div className={styles.loading}>
            <Spin size="large" />
          </div>
        ) : mfaChallenge ? (
          <div className={styles.main}>
            <MfaChallengePanel challenge={mfaChallenge} onVerified={completeMfa} />
          </div>
        ) : bindMode ? (
          <div className={styles.main}>
            <BindIdp onBack={cancelBind} onRequireMfa={refreshMfaChallenge} />
          </div>
        ) : forgetPassword ? (
          <div className={styles.main}>
            <ForgetPassword onClose={() => setForgetPassword(false)} />
          </div>
        ) : (
          <div className={styles.main}>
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
          </div>
        )}
      </div>
    </div>
  );
};

export default LoginPage;
