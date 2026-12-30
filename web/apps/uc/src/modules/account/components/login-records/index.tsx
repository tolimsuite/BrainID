import { useTranslation } from '@brainid/site-i18n/react';
import { Reveal } from '@brainid/site-motion';
import { useSystemConfig } from '@brainid/site-ui';
import { Avatar, Button, Empty, Result, Table } from 'antd';
import type { TableProps } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import {
  formatDateTime,
  formatGeoLocation,
  formatRelativeTime,
  formatUserAgent,
  loginRecordAppName,
  loginRecordIconUrl,
  loginRecordMethodLabel
} from '../../model';
import type { AccountLoginRecord } from '../../model';
import { fetchLoginRecords } from '../../requests';
import useStyles from './style';

export const LoginRecordsView = (): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();
  const { iconUrl: systemIconUrl } = useSystemConfig();
  const [items, setItems] = useState<AccountLoginRecord[]>([]);
  const [total, setTotal] = useState(0);
  const [current, setCurrent] = useState(1);
  const [pageSize, setPageSize] = useState(10);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);
    void fetchLoginRecords({ current, pageSize })
      .then((result) => {
        if (!active) {
          return;
        }
        setItems(result.items);
        setTotal(result.total);
      })
      .catch(() => {
        if (!active) {
          return;
        }
        setItems([]);
        setTotal(0);
        setFailed(true);
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [current, pageSize, reloadKey]);

  const none = t('page.account.common.none');
  const columns: TableProps<AccountLoginRecord>['columns'] = [
    {
      title: t('page.account.login_records.columns.app'),
      key: 'app',
      width: 220,
      render: (_, record) => {
        const name = loginRecordAppName(record, t);
        const iconUrl = loginRecordIconUrl(record, systemIconUrl);
        const initial = Array.from(name)[0]?.toUpperCase() ?? '-';
        return (
          <div className={styles.appCell}>
            <Avatar
              shape="square"
              size={36}
              src={iconUrl}
              alt={name}
              className={styles.appIcon}
            >
              {initial}
            </Avatar>
            <span className={styles.appName} title={name}>
              {name}
            </span>
          </div>
        );
      }
    },
    {
      title: t('page.account.login_records.columns.method'),
      key: 'method',
      width: 180,
      render: (_, record) => {
        const methodLabel = loginRecordMethodLabel(record, t);
        const statusLabel =
          record.status === 'success'
            ? t('page.account.login_records.status.success')
            : record.status === 'fail'
              ? t('page.account.login_records.status.fail')
              : undefined;
        const statusClass =
          record.status === 'success'
            ? styles.statusSuccess
            : record.status === 'fail'
              ? styles.statusFail
              : styles.statusMuted;
        return (
          <div className={styles.stack}>
            <span>{methodLabel}</span>
            {statusLabel ? <span className={statusClass}>{statusLabel}</span> : null}
          </div>
        );
      }
    },
    {
      title: t('page.account.login_records.columns.device'),
      key: 'device',
      width: 190,
      render: (_, record) => {
        const parts = formatUserAgent(record.userAgent);
        return (
          <div className={styles.stack}>
            <span>
              {t('page.account.login_records.device_line', {
                value: parts.device ?? none
              })}
            </span>
            <span>
              {t('page.account.login_records.system_line', {
                value: parts.system ?? none
              })}
            </span>
          </div>
        );
      }
    },
    {
      title: t('page.account.login_records.columns.ip'),
      key: 'ip',
      width: 220,
      render: (_, record) => {
        const geo = formatGeoLocation(record.geoLocation);
        return (
          <div className={styles.stack}>
            <span>
              {t('page.account.login_records.ip_line', { value: geo.ip ?? none })}
            </span>
            <span className={styles.accent}>
              {t('page.account.login_records.location_line', {
                value: geo.location ?? t('page.account.common.unavailable')
              })}
            </span>
          </div>
        );
      }
    },
    {
      title: t('page.account.login_records.columns.time'),
      key: 'time',
      width: 210,
      render: (_, record) => {
        const absolute = formatDateTime(record.eventTime);
        const relative = formatRelativeTime(record.eventTime, t);
        return (
          <div className={styles.stack}>
            <span>{absolute ?? none}</span>
            {relative ? <span className={styles.relativeTime}>{relative}</span> : null}
          </div>
        );
      }
    }
  ];

  if (failed) {
    return (
      <Reveal className={styles.root}>
        <div className={styles.statePanel}>
          <Result
            status="error"
            title={t('page.account.login_records.load_failed')}
            extra={
              <Button onClick={() => setReloadKey((key) => key + 1)}>
                {t('page.account.login_records.retry')}
              </Button>
            }
          />
        </div>
      </Reveal>
    );
  }

  return (
    <Reveal className={styles.root}>
      <div className={styles.tableWrap}>
        <Table<AccountLoginRecord>
          rowKey={(record) =>
            record.id ??
            [
              record.eventTime,
              record.eventType,
              record.appId,
              record.appCode,
              record.method
            ]
              .filter(Boolean)
              .join(':')
          }
          columns={columns}
          dataSource={items}
          loading={loading}
          scroll={{ x: 1000 }}
          onChange={(pagination) => {
            const nextSize = pagination.pageSize ?? pageSize;
            if (nextSize !== pageSize) {
              setPageSize(nextSize);
              setCurrent(1);
              return;
            }
            setCurrent(pagination.current ?? 1);
          }}
          pagination={{
            current,
            pageSize,
            total,
            showTotal: (count) =>
              t('page.account.login_records.total', { total: count }),
            showSizeChanger: true,
            showQuickJumper: true,
            pageSizeOptions: [10, 20, 50],
            locale: {
              items_per_page: t('page.account.pagination.items_per_page'),
              jump_to: t('page.account.pagination.jump_to'),
              page: t('page.account.pagination.page'),
              prev_page: t('page.account.pagination.prev_page'),
              next_page: t('page.account.pagination.next_page'),
              jump_to_confirm: t('page.account.pagination.jump_to_confirm')
            }
          }}
          locale={{
            emptyText: (
              <Empty
                image={Empty.PRESENTED_IMAGE_SIMPLE}
                description={t('page.account.login_records.empty')}
              />
            )
          }}
        />
      </div>
    </Reveal>
  );
};

export default LoginRecordsView;
