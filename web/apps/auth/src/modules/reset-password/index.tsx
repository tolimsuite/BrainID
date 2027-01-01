import { useTranslation } from '@brainid/site-i18n/react';
import { Reveal } from '@brainid/site-motion';
import { ProForm, ProFormText } from '@ant-design/pro-components';
import { message, Spin } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { AuthUtilities } from '../../components/auth-utilities';
import { Brand } from '../../components/brand';
import { SESSION_STATUS } from '../../constant';
import { continueLogin, fetchSessionStatus } from '../../requests';
import { resolvePasswordResetContinuation } from './model';
import { resetPassword } from './service';
import useStyles from './style';

interface ResetPasswordFormValues {
  oldPassword: string;
  newPassword: string;
  confirmPassword: string;
}

function readErrorMessage(reason: unknown): string | undefined {
  if (typeof reason !== 'object' || reason === null || !('response' in reason)) {
    return undefined;
  }
  const data = (reason as { response?: { data?: { message?: unknown } } }).response?.data;
  return typeof data?.message === 'string' && data.message ? data.message : undefined;
}

export const ResetPasswordPage = (): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();
  const [ready, setReady] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    let active = true;
    void fetchSessionStatus()
      .then((status) => {
        if (!active) {
          return;
        }
        if (!status?.authenticated) {
          window.location.replace('/login');
          return;
        }
        if (status.status !== SESSION_STATUS.REQUIRE_RESET_PASSWORD) {
          window.location.replace('/');
          return;
        }
        setReady(true);
      })
      .catch(() => {
        if (active) {
          window.location.replace('/login');
        }
      });
    return () => {
      active = false;
    };
  }, []);

  const handleFinish = async (values: ResetPasswordFormValues): Promise<boolean> => {
    setSubmitting(true);
    try {
      const result = await resetPassword(values.oldPassword, values.newPassword);
      if (result.success) {
        message.success(t('pages.reset_password.success'));
        const continuation = resolvePasswordResetContinuation(window.location.search);
        if (continuation.kind === 'redirect') {
          window.location.replace(continuation.url);
        } else {
          continueLogin();
        }
        return true;
      }
      message.error(result.message ?? t('pages.reset_password.error'));
    } catch (reason) {
      message.error(readErrorMessage(reason) ?? t('pages.reset_password.error'));
    } finally {
      setSubmitting(false);
    }
    return false;
  };

  return (
    <Reveal className={styles.container}>
      <AuthUtilities className={styles.utility} />
      <div className={styles.brand}>
        <Brand />
      </div>
      <Reveal className={styles.card} delay={0.06}>
        {!ready ? (
          <div className={styles.loading}>
            <Spin size="large" />
          </div>
        ) : (
          <div className={styles.main}>
            <div className={styles.title}>{t('pages.reset_password.title')}</div>
            <div className={styles.description}>{t('pages.reset_password.description')}</div>
            <ProForm<ResetPasswordFormValues>
              autoComplete="off"
              submitter={{
                searchConfig: { submitText: t('pages.reset_password.submit') },
                resetButtonProps: { style: { display: 'none' } },
                submitButtonProps: {
                  loading: submitting,
                  size: 'large',
                  style: { width: '100%' }
                }
              }}
              onFinish={handleFinish}
            >
              <ProFormText.Password
                name="oldPassword"
                label={t('pages.reset_password.old_password')}
                fieldProps={{ autoComplete: 'current-password' }}
                rules={[
                  {
                    required: true,
                    message: t('pages.reset_password.old_password.required')
                  }
                ]}
              />
              <ProFormText.Password
                name="newPassword"
                label={t('pages.reset_password.new_password')}
                fieldProps={{ autoComplete: 'new-password' }}
                rules={[
                  {
                    required: true,
                    message: t('pages.reset_password.new_password.required')
                  },
                  ({ getFieldValue }) => ({
                    validator: async (_rule, value: string) => {
                      if (!value || value !== getFieldValue('oldPassword')) {
                        return;
                      }
                      throw new Error(t('pages.reset_password.new_password.same_as_old'));
                    }
                  })
                ]}
              />
              <ProFormText.Password
                name="confirmPassword"
                label={t('pages.reset_password.confirm_password')}
                dependencies={['newPassword']}
                fieldProps={{ autoComplete: 'new-password' }}
                rules={[
                  {
                    required: true,
                    message: t('pages.reset_password.confirm_password.required')
                  },
                  ({ getFieldValue }) => ({
                    validator: async (_rule, value: string) => {
                      if (!value || value === getFieldValue('newPassword')) {
                        return;
                      }
                      throw new Error(t('pages.reset_password.confirm_password.mismatch'));
                    }
                  })
                ]}
              />
            </ProForm>
          </div>
        )}
      </Reveal>
    </Reveal>
  );
};

export default ResetPasswordPage;
