import { ReloadOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { Reveal } from '@brainid/site-motion';
import { Alert } from '@brainid/site-ui';
import {
  App as AntdApp,
  Button,
  Empty,
  Popconfirm,
  Result,
  Table,
  Typography,
  message as staticMessage
} from 'antd';
import type { TableProps } from 'antd';
import { useCallback, useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import {
  formatDateTime,
  formatGeoLocation,
  formatRelativeTime,
  formatUserAgent
} from '../../model';
import type { AccountOnlineSession } from '../../requests';
import {
  fetchOnlineSessions,
  removeSession,
  removeSessionDevice
} from '../../requests';
import useStyles from './style';

function sessionIdOf(session: AccountOnlineSession): string | undefined {
  return session.sessionId?.trim() || session.id?.trim() || undefined;
}

function sessionKey(session: AccountOnlineSession): string {
  return (
    sessionIdOf(session) ||
    session.deviceId?.trim() ||
    `${session.username ?? ''}:${session.loginTime ?? ''}`
  );
}

function hasLogoutTarget(session: AccountOnlineSession): boolean {
  return Boolean(
    session.deviceId?.trim() ||
      session.sessionIds?.length ||
      sessionIdOf(session)
  );
}

export const DevicesView = (): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();
  const { message: contextMessage } = AntdApp.useApp();
  const message =
    typeof contextMessage?.success === 'function' ? contextMessage : staticMessage;
  const [sessions, setSessions] = useState<AccountOnlineSession[]>([]);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);
  const [revokingKey, setRevokingKey] = useState<string | null>(null);

  const loadSessions = useCallback(async (): Promise<void> => {
    setLoading(true);
    setFailed(false);
    try {
      setSessions(await fetchOnlineSessions());
    } catch {
      setSessions([]);
      setFailed(true);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadSessions();
  }, [loadSessions]);

  const handleLogout = async (session: AccountOnlineSession): Promise<void> => {
    const deviceId = session.deviceId?.trim();
    const sessionIds = session.sessionIds?.length
      ? session.sessionIds.join(',')
      : sessionIdOf(session);
    if (!deviceId && !sessionIds) {
      message.error(t('app.operation_failed'));
      return;
    }
    const key = sessionKey(session);
    setRevokingKey(key);
    try {
      const result = deviceId
        ? await removeSessionDevice(deviceId)
        : await removeSession(sessionIds as string);
      if (result.success) {
        message.success(t('page.account.devices.logout_success'));
        await loadSessions();
        return;
      }
      message.error(result.message ?? t('app.operation_failed'));
    } catch {
      message.error(t('app.operation_failed'));
    } finally {
      setRevokingKey(null);
    }
  };

  const none = t('page.account.common.none');
  const columns: TableProps<AccountOnlineSession>['columns'] = [
    {
      title: t('page.account.devices.columns.session'),
      key: 'session',
      width: 190,
      render: (_, session) => {
        const sessionId = sessionIdOf(session);
        if (!sessionId) {
          return <span className={styles.muted}>{none}</span>;
        }
        return (
          <Typography.Text
            code
            className={styles.token}
            ellipsis={{ tooltip: sessionId }}
            copyable={{
              text: sessionId,
              tooltips: [
                t('page.account.devices.copy'),
                t('page.account.devices.copied')
              ]
            }}
          >
            {sessionId}
          </Typography.Text>
        );
      }
    },
    {
      title: t('page.account.devices.columns.device'),
      key: 'device',
      width: 190,
      render: (_, session) => {
        const parts = formatUserAgent(session.userAgent);
        return (
          <div className={styles.stack}>
            <span>
              {t('page.account.devices.device_line', { value: parts.device ?? none })}
            </span>
            <span>
              {t('page.account.devices.system_line', { value: parts.system ?? none })}
            </span>
          </div>
        );
      }
    },
    {
      title: t('page.account.devices.columns.ip'),
      key: 'ip',
      width: 220,
      render: (_, session) => {
        const geo = formatGeoLocation(session.geoLocation);
        return (
          <div className={styles.stack}>
            <span>{t('page.account.devices.ip_line', { value: geo.ip ?? none })}</span>
            <span className={styles.accent}>
              {t('page.account.devices.location_line', {
                value: geo.location ?? t('page.account.common.unavailable')
              })}
            </span>
          </div>
        );
      }
    },
    {
      title: t('page.account.devices.columns.time'),
      key: 'time',
      width: 230,
      render: (_, session) => {
        const loginTime = formatDateTime(session.loginTime);
        const expireTime = formatDateTime(session.expireTime);
        const loginRelative = formatRelativeTime(session.loginTime, t);
        const expireRelative = formatRelativeTime(session.expireTime, t);
        return (
          <div className={styles.stack}>
            <div className={styles.inline}>
              <span>
                {t('page.account.devices.login_time_line', { value: loginTime ?? none })}
              </span>
              {loginRelative ? <span className={styles.relative}>{loginRelative}</span> : null}
            </div>
            <div className={styles.inline}>
              <span>
                {t('page.account.devices.expire_time_line', {
                  value: expireTime ?? none
                })}
              </span>
              {expireRelative ? (
                <span className={styles.relative}>{expireRelative}</span>
              ) : null}
            </div>
          </div>
        );
      }
    },
    {
      title: t('page.account.devices.columns.action'),
      key: 'action',
      width: 120,
      render: (_, session) => {
        if (session.current) {
          return (
            <Button size="small" disabled className={styles.currentButton}>
              {t('page.account.devices.current')}
            </Button>
          );
        }
        const key = sessionKey(session);
        const targetAvailable = hasLogoutTarget(session);
        return (
          <Popconfirm
            title={t('page.account.devices.logout_confirm')}
            okText={t('app.confirm')}
            cancelText={t('app.cancel')}
            okButtonProps={{ danger: true }}
            onConfirm={() => handleLogout(session)}
          >
            <Button
              type="link"
              danger
              size="small"
              loading={revokingKey === key}
              disabled={!targetAvailable}
            >
              {t('page.account.devices.logout')}
            </Button>
          </Popconfirm>
        );
      }
    }
  ];

  const renderBody = (): ReactElement => {
    if (failed) {
      return (
        <div className={styles.statePanel}>
          <Result
            status="error"
            title={t('page.account.devices.load_failed')}
            extra={
              <Button onClick={() => void loadSessions()}>
                {t('page.account.devices.retry')}
              </Button>
            }
          />
        </div>
      );
    }
    return (
      <div className={styles.tableWrap}>
        <Table<AccountOnlineSession>
          rowKey={(session) =>
            [
              sessionIdOf(session),
              session.deviceId,
              session.loginTime,
              session.username,
              session.expireTime
            ]
              .filter(Boolean)
              .join(':') || sessionKey(session)
          }
          columns={columns}
          dataSource={sessions}
          loading={loading}
          pagination={false}
          scroll={{ x: 950 }}
          locale={{
            emptyText: (
              <Empty
                image={Empty.PRESENTED_IMAGE_SIMPLE}
                description={t('page.account.devices.empty')}
              />
            )
          }}
        />
      </div>
    );
  };

  return (
    <Reveal className={styles.root}>
      <div className={styles.toolbar}>
        <Alert
          className={styles.alert}
          type="warning"
          showIcon
          message={t('page.account.devices.summary', { count: sessions.length })}
        />
        <Button
          icon={<ReloadOutlined aria-hidden="true" />}
          loading={loading}
          onClick={() => void loadSessions()}
        >
          {t('page.account.devices.refresh')}
        </Button>
      </div>
      {renderBody()}
    </Reveal>
  );
};

export default DevicesView;
