import { useTranslation } from '@brainid/site-i18n/react';
import { ProForm, ProFormCheckbox } from '@ant-design/pro-components';
import type { ProFormInstance } from '@ant-design/pro-components';
import { Flex, message, Spin, Tabs } from 'antd';
import { useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { Brand } from '@/components/brand';
import { ForgetPassword } from './components/forget-password';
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
  const { ready, submitting, submit } = useLogin({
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
        ) : forgetPassword ? (
          <div className={styles.main}>
            <ForgetPassword onClose={() => setForgetPassword(false)} />
          </div>
        ) : (
          <div className={styles.main}>
            <div className={styles.title}>{t('pages.login.title')}</div>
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
                  htmlType: 'submit',
                  style: { width: '100%' }
                }
              }}
              onFinish={(values) => {
                void submit(loginType, values);
              }}
            >
              <Tabs
                activeKey={loginType}
                destroyInactiveTabPane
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
                <a onClick={() => setForgetPassword(true)}>
                  {t('pages.login.forgot-password')}
                </a>
              </Flex>
            </ProForm>
          </div>
        )}
      </div>
    </div>
  );
};

export default LoginPage;
