import { LockOutlined, MailOutlined, MobileOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { Reveal } from '@brainid/site-motion';
import { Alert, Button, Input, Space, Spin, Tabs, Typography, message } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import type { MfaChallenge, MfaMethod, MfaTotpSetupResult } from '../../requests';
import {
  sendMfaCode,
  setupMfaTotp,
  verifyMfaCode
} from '../../requests';
import useStyles from './style';

interface MfaChallengeProps {
  challenge: MfaChallenge;
  onVerified: () => Promise<void>;
}

const METHOD_ICON: Record<MfaMethod, ReactElement> = {
  SMS: <MobileOutlined />,
  EMAIL: <MailOutlined />,
  OTP: <LockOutlined />
};

export const MfaChallengePanel = ({
  challenge,
  onVerified
}: MfaChallengeProps): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();
  const methods = challenge.methods ?? [];
  const [activeMethod, setActiveMethod] = useState<MfaMethod | undefined>(methods[0]);
  const [code, setCode] = useState('');
  const [sent, setSent] = useState(false);
  const [sending, setSending] = useState(false);
  const [verifying, setVerifying] = useState(false);
  const [totpSetup, setTotpSetup] = useState<MfaTotpSetupResult>();
  const [totpLoading, setTotpLoading] = useState(false);
  const [totpFailed, setTotpFailed] = useState(false);

  useEffect(() => {
    setCode('');
    setSent(false);
  }, [activeMethod]);

  useEffect(() => {
    if (
      activeMethod !== 'OTP' ||
      challenge.totpBound ||
      totpSetup ||
      totpFailed
    ) {
      return;
    }
    let active = true;
    setTotpLoading(true);
    setTotpFailed(false);
    void setupMfaTotp()
      .then((result) => {
        if (!active) {
          return;
        }
        if (result.success && result.result) {
          setTotpSetup(result.result);
        } else {
          setTotpFailed(true);
        }
      })
      .catch(() => {
        if (active) {
          setTotpFailed(true);
        }
      })
      .finally(() => {
        if (active) {
          setTotpLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [activeMethod, challenge.totpBound, totpFailed, totpSetup]);

  const sendCode = async (): Promise<void> => {
    if (!activeMethod || activeMethod === 'OTP') {
      return;
    }
    setSending(true);
    try {
      const result = await sendMfaCode(activeMethod);
      if (result.success) {
        setSent(true);
        message.success(t('pages.login.mfa.send_success'));
      } else {
        message.error(result.message ?? t('pages.login.mfa.send_failed'));
      }
    } catch {
      message.error(t('pages.login.mfa.send_failed'));
    } finally {
      setSending(false);
    }
  };

  const verifyCode = async (): Promise<void> => {
    if (!activeMethod) {
      return;
    }
    const normalizedCode = code.trim();
    if (!/^\d{6}$/.test(normalizedCode)) {
      message.error(t('pages.login.mfa.code.invalid'));
      return;
    }
    setVerifying(true);
    try {
      const result = await verifyMfaCode(activeMethod, normalizedCode);
      if (result.success) {
        await onVerified();
      } else {
        message.error(result.message ?? t('pages.login.mfa.verify_failed'));
      }
    } catch {
      message.error(t('pages.login.mfa.verify_failed'));
    } finally {
      setVerifying(false);
    }
  };

  const renderMethodContent = (method: MfaMethod): ReactElement => {
    if (method === 'OTP') {
      const needsSetup = !challenge.totpBound && !totpSetup?.bound;
      return (
        <Reveal className={styles.section}>
          <Typography.Paragraph className={styles.hint}>
            {t(
              needsSetup
                ? 'pages.login.mfa.otp.setup_hint'
                : 'pages.login.mfa.otp.hint'
            )}
          </Typography.Paragraph>
          {totpLoading && (
            <Space>
              <Spin size="small" />
              <Typography.Text type="secondary">
                {t('pages.login.mfa.otp.loading')}
              </Typography.Text>
            </Space>
          )}
          {totpFailed && (
            <Alert
              type="error"
              showIcon
              title={t('pages.login.mfa.otp.setup_failed')}
            />
          )}
          {needsSetup && totpSetup?.secret && (
            <div className={styles.setupBox}>
              <Space direction="vertical" size="small">
                <Typography.Text strong>
                  {t('pages.login.mfa.otp.secret')}
                </Typography.Text>
                <Typography.Text className={styles.codeValue} code copyable>
                  {totpSetup.secret}
                </Typography.Text>
                {totpSetup.otpauthUri && (
                  <>
                    <Typography.Text strong>
                      {t('pages.login.mfa.otp.uri')}
                    </Typography.Text>
                    <Typography.Text className={styles.codeValue} code copyable>
                      {totpSetup.otpauthUri}
                    </Typography.Text>
                  </>
                )}
              </Space>
            </div>
          )}
        </Reveal>
      );
    }
    return (
      <Reveal className={styles.section}>
        <Typography.Paragraph className={styles.hint}>
          {t(
            method === 'SMS'
              ? 'pages.login.mfa.method.sms.desc'
              : 'pages.login.mfa.method.email.desc'
          )}
        </Typography.Paragraph>
        <Button
          type="default"
          size="large"
          block
          loading={sending}
          onClick={() => void sendCode()}
        >
          {t(
            sent
              ? 'pages.login.mfa.resend'
              : 'pages.login.mfa.send'
          )}
        </Button>
      </Reveal>
    );
  };

  if (methods.length === 0) {
    return (
      <Reveal className={styles.wrapper}>
        <div className={styles.heading}>
          <LockOutlined />
          {t('pages.login.mfa.title')}
        </div>
        <Alert
          type="warning"
          showIcon
          title={t('pages.login.mfa.no_methods')}
        />
        <Button size="large" onClick={() => window.location.reload()}>
          {t('pages.login.mfa.reload')}
        </Button>
      </Reveal>
    );
  }

  return (
    <Reveal className={styles.wrapper}>
      <div className={styles.heading}>
        <LockOutlined />
        {t('pages.login.mfa.title')}
      </div>
      <p className={styles.description}>{t('pages.login.mfa.description')}</p>
      <Tabs
        activeKey={activeMethod}
        onChange={(key) => setActiveMethod(key as MfaMethod)}
        items={methods.map((method) => ({
          key: method,
          label: (
            <span>
              {METHOD_ICON[method]} {t(`pages.login.mfa.method.${method.toLowerCase()}`)}
            </span>
          ),
          children: renderMethodContent(method)
        }))}
      />
      {activeMethod && (
        <div className={styles.section}>
          <Typography.Text>{t('pages.login.mfa.code')}</Typography.Text>
          <Input
            size="large"
            value={code}
            maxLength={6}
            inputMode="numeric"
            autoComplete="one-time-code"
            placeholder={t('pages.login.mfa.code.placeholder')}
            onChange={(event) => setCode(event.target.value.replace(/\D/g, '').slice(0, 6))}
            onPressEnter={() => void verifyCode()}
          />
          <Button
            type="primary"
            size="large"
            block
            loading={verifying}
            onClick={() => void verifyCode()}
          >
            {t('pages.login.mfa.verify')}
          </Button>
        </div>
      )}
    </Reveal>
  );
};

export default MfaChallengePanel;
