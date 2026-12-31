import type { MfaConfigurationResult } from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import { Reveal } from '@brainid/site-motion';
import { PageContainer } from '@brainid/site-ui';
import { App, Card, Col, Row, Spin, Switch, Tag, theme, Typography } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import MethodIcon from './components/method-icon';
import type { MfaMethod } from './data';
import { MFA_METHODS } from './data';
import { getMfaConfiguration, saveMfaConfiguration } from './service';
import useStyles from './style';

interface MfaMethodMeta {
  titleKey: string;
  descriptionKey: string;
}

const METHOD_META: Record<MfaMethod, MfaMethodMeta> = {
  SMS: {
    titleKey: 'pages.authn.mfa.method.sms.title',
    descriptionKey: 'pages.authn.mfa.method.sms.description'
  },
  EMAIL: {
    titleKey: 'pages.authn.mfa.method.email.title',
    descriptionKey: 'pages.authn.mfa.method.email.description'
  },
  OTP: {
    titleKey: 'pages.authn.mfa.method.otp.title',
    descriptionKey: 'pages.authn.mfa.method.otp.description'
  },
  FACE: {
    titleKey: 'pages.authn.mfa.method.face.title',
    descriptionKey: 'pages.authn.mfa.method.face.description'
  },
  FINGERPRINT: {
    titleKey: 'pages.authn.mfa.method.fingerprint.title',
    descriptionKey: 'pages.authn.mfa.method.fingerprint.description'
  }
};

export const MfaPage = (): ReactElement => {
  const t = useTranslation();
  const { message } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('authn:manage');
  const { token } = theme.useToken();
  const { styles } = useStyles();
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState<MfaMethod>();
  const [configuration, setConfiguration] = useState<MfaConfigurationResult>({
    enabledMethods: [],
    supportedMethods: []
  });

  useEffect(() => {
    let active = true;
    setLoading(true);
    void getMfaConfiguration()
      .then((result) => {
        if (active && result) {
          setConfiguration(result);
        }
      })
      .catch(() => {
        if (active) {
          message.error(t('pages.authn.mfa.load_failed'));
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [message, t]);

  const enabledMethods = configuration.enabledMethods ?? [];
  const supportedMethods = configuration.supportedMethods ?? [];

  const onToggle = async (method: MfaMethod, checked: boolean): Promise<void> => {
    if (!canManage) {
      return;
    }
    const previous = configuration;
    const nextMethods = checked
      ? [...enabledMethods, method]
      : enabledMethods.filter((enabledMethod) => enabledMethod !== method);
    setSaving(method);
    setConfiguration({ ...configuration, enabledMethods: nextMethods });
    try {
      const { success } = await saveMfaConfiguration(nextMethods);
      if (success) {
        message.success(t('pages.authn.mfa.save_success'));
      } else {
        setConfiguration(previous);
        message.error(t('pages.authn.mfa.save_failed'));
      }
    } catch {
      setConfiguration(previous);
      message.error(t('pages.authn.mfa.save_failed'));
    } finally {
      setSaving(undefined);
    }
  };

  return (
    <PageContainer content={t('pages.authn.mfa.description')}>
      <Spin spinning={loading}>
        <Row gutter={[32, 32]}>
          {MFA_METHODS.map((method, index) => {
            const meta = METHOD_META[method];
            const supported = supportedMethods.includes(method);
            const title = t(meta.titleKey);
            return (
              <Col key={method} xs={24} md={12}>
                <Reveal delay={index * 0.04}>
                  <Card
                    className={styles.methodCard}
                    styles={{
                      body: {
                        padding: `${token.paddingXL}px ${token.paddingXL + 8}px`
                      }
                    }}
                  >
                    <div className={styles.methodContent}>
                      <div className={styles.methodIcon} aria-hidden="true">
                        <MethodIcon method={method} />
                      </div>
                      <div className={styles.methodBody}>
                        <div className={styles.methodTitle}>
                          <span>{title}</span>
                          {!supported && (
                            <Tag>{t('pages.authn.mfa.unsupported')}</Tag>
                          )}
                        </div>
                        <Typography.Paragraph
                          type="secondary"
                          className={styles.methodDescription}
                        >
                          {t(meta.descriptionKey)}
                        </Typography.Paragraph>
                      </div>
                      <Switch
                        aria-label={title}
                        checked={supported && enabledMethods.includes(method)}
                        disabled={!supported || !canManage || Boolean(saving)}
                        loading={saving === method}
                        onChange={(checked) => void onToggle(method, checked)}
                      />
                    </div>
                  </Card>
                </Reveal>
              </Col>
            );
          })}
        </Row>
      </Spin>
    </PageContainer>
  );
};

export default MfaPage;
