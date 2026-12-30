import type { OnlineSession } from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import { Reveal } from '@brainid/site-motion';
import { Button, Empty, List, Popconfirm, Tag, message } from 'antd';
import { createStyles } from 'antd-style';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { fetchOnlineSessions, removeSession, removeSessionDevice } from '../requests';

const useStyles = createStyles(({ token, css }) => ({
  section: css({
    marginTop: 'var(--brainid-space-8)',
    paddingTop: 'var(--brainid-space-6)',
    borderTop: '1px solid var(--brainid-border-subtle)'
  }),
  header: css({
    marginBottom: 'var(--brainid-space-4)'
  }),
  title: css({
    margin: 0,
    color: token.colorText,
    fontSize: 16,
    fontWeight: 600,
    lineHeight: 1.4
  }),
  description: css({
    margin: 'var(--brainid-space-1) 0 0',
    color: token.colorTextSecondary,
    fontSize: 13,
    lineHeight: 1.6
  }),
  titleRow: css({
    display: 'flex',
    flexWrap: 'wrap',
    alignItems: 'center',
    gap: 'var(--brainid-space-2)'
  }),
  tags: css({
    display: 'inline-flex',
    flexWrap: 'wrap',
    gap: 4
  }),
  meta: css({
    display: 'flex',
    flexWrap: 'wrap',
    gap: 'var(--brainid-space-1) var(--brainid-space-4)',
    marginTop: 'var(--brainid-space-2)',
    color: token.colorTextSecondary,
    fontSize: 12,
    lineHeight: 1.6,
    overflowWrap: 'anywhere'
  })
}));

function sessionKey(session: OnlineSession): string {
  return (
    session.sessionId ||
    session.id ||
    session.deviceId ||
    `${session.username ?? ''}:${session.loginTime ?? ''}`
  );
}

function sessionIdOf(session: OnlineSession): string | undefined {
  return session.sessionId ?? session.id;
}

function formatDevice(session: OnlineSession, fallback: string): string {
  const agent = session.userAgent;
  const browser = [agent?.browser, agent?.browserMajorVersion]
    .filter((value) => Boolean(value))
    .join(' ');
  const parts = [browser, agent?.platform, agent?.deviceType].filter((value) =>
    Boolean(value)
  );
  return parts.join(' · ') || fallback;
}

export const SessionManagement = (): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();
  const [loading, setLoading] = useState(true);
  const [sessions, setSessions] = useState<OnlineSession[]>([]);
  const [revokingKey, setRevokingKey] = useState<string | null>(null);

  const loadSessions = async (showLoading = true): Promise<void> => {
    if (showLoading) {
      setLoading(true);
    }
    try {
      setSessions(await fetchOnlineSessions());
    } catch {
      if (showLoading) {
        setSessions([]);
        message.error(t('page.account.sessions.load_failed'));
      } else {
        message.error(t('app.operation_failed'));
      }
    } finally {
      if (showLoading) {
        setLoading(false);
      }
    }
  };

  useEffect(() => {
    void loadSessions();
  }, []);

  const handleLogout = async (session: OnlineSession): Promise<void> => {
    const deviceId = session.deviceId?.trim();
    const sessionId = sessionIdOf(session)?.trim();
    if (!deviceId && !sessionId) {
      message.error(t('app.operation_failed'));
      return;
    }
    const key = sessionKey(session);
    setRevokingKey(key);
    try {
      const result = deviceId
        ? await removeSessionDevice(deviceId)
        : await removeSession(sessionId as string);
      if (result.success) {
        message.success(t('page.account.sessions.logout_success'));
        await loadSessions(false);
        return;
      }
      message.error(result.message ?? t('app.operation_failed'));
    } catch {
      message.error(t('app.operation_failed'));
    } finally {
      setRevokingKey(null);
    }
  };

  const renderDetails = (session: OnlineSession): ReactElement => {
    const geoLocation = session.geoLocation;
    const location = [
      geoLocation?.countryName,
      geoLocation?.provinceName,
      geoLocation?.cityName
    ]
      .filter((value) => Boolean(value))
      .join(' / ');
    const sessionId = sessionIdOf(session);
    const details = [
      geoLocation?.ip ? t('page.account.sessions.ip', { ip: geoLocation.ip }) : undefined,
      location ? t('page.account.sessions.location', { location }) : undefined,
      session.loginTime
        ? t('page.account.sessions.login_time', { time: session.loginTime })
        : undefined,
      session.lastRequest
        ? t('page.account.sessions.last_request', { time: session.lastRequest })
        : undefined,
      session.deviceId
        ? t('page.account.sessions.device_id', { deviceId: session.deviceId })
        : undefined,
      sessionId ? t('page.account.sessions.session_id', { sessionId }) : undefined
    ].filter((value): value is string => Boolean(value));

    return (
      <div className={styles.meta}>
        {details.map((detail) => (
          <span key={detail}>{detail}</span>
        ))}
      </div>
    );
  };

  return (
    <Reveal>
      <section className={styles.section} aria-labelledby="account-sessions-title">
        <div className={styles.header}>
          <h3 className={styles.title} id="account-sessions-title">
            {t('page.account.sessions.title')}
          </h3>
          <p className={styles.description}>{t('page.account.sessions.description')}</p>
        </div>
        <List
          loading={loading}
          dataSource={sessions}
          locale={{
            emptyText: (
              <Empty
                image={Empty.PRESENTED_IMAGE_SIMPLE}
                description={t('page.account.sessions.empty')}
              />
            )
          }}
          renderItem={(session) => {
            const key = sessionKey(session);
            const deviceLabel = formatDevice(session, t('page.account.sessions.unknown_device'));
            const hasTarget = Boolean(session.deviceId?.trim() || sessionIdOf(session)?.trim());
            return (
              <List.Item
                key={key}
                actions={[
                  <Popconfirm
                    key="logout"
                    title={t('page.account.sessions.logout_confirm', { device: deviceLabel })}
                    okText={t('app.confirm')}
                    cancelText={t('app.cancel')}
                    okButtonProps={{ danger: true }}
                    onConfirm={() => handleLogout(session)}
                  >
                    <Button
                      type="link"
                      danger
                      loading={revokingKey === key}
                      disabled={!hasTarget}
                    >
                      {t('page.account.sessions.logout')}
                    </Button>
                  </Popconfirm>
                ]}
              >
                <List.Item.Meta
                  title={
                    <div className={styles.titleRow}>
                      <span>{deviceLabel}</span>
                      <span className={styles.tags}>
                        {session.appCode && <Tag>{session.appCode}</Tag>}
                        {session.loginType && <Tag>{session.loginType}</Tag>}
                      </span>
                    </div>
                  }
                  description={renderDetails(session)}
                />
              </List.Item>
            );
          }}
        />
      </section>
    </Reveal>
  );
};

export default SessionManagement;
