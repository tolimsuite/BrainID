import type { LoginAppsHistory } from '@brainid/api-client';

import { AuditLogList, formatLogTime, type AuditLogColumn } from '../../../components/audit-log';
import { useI18n } from '../../../i18n';
import { fetchLoginAppsHistory } from '../../../services/history';

export function AccessLogsPage() {
  const { t, locale } = useI18n();

  const columns: AuditLogColumn<LoginAppsHistory>[] = [
    {
      key: 'user',
      header: t('logs.access.columns.user'),
      cell: (row) => (
        <div className="min-w-0 max-w-xs">
          <p className="truncate font-medium">{row.displayName || row.username || '—'}</p>
          <p className="truncate text-xs text-muted-foreground">{row.username || '—'}</p>
        </div>
      )
    },
    {
      key: 'application',
      header: t('logs.access.columns.application'),
      cell: (row) => <span className="font-medium">{row.appName || '—'}</span>
    },
    {
      key: 'session',
      header: t('logs.access.columns.session'),
      cell: (row) => (
        <span className="inline-block max-w-[180px] truncate font-mono text-xs text-muted-foreground">
          {row.sessionId || '—'}
        </span>
      )
    },
    {
      key: 'loginTime',
      header: t('logs.access.columns.loginTime'),
      cell: (row) => (
        <span className="whitespace-nowrap text-xs text-muted-foreground">
          {formatLogTime(row.loginTime, locale)}
        </span>
      )
    }
  ];

  return (
    <AuditLogList<LoginAppsHistory>
      title={t('logs.access.title')}
      searchKey="displayName"
      searchPlaceholder={t('logs.access.searchPlaceholder')}
      columns={columns}
      rowKey={(row) => row.id ?? ''}
      fetchPage={fetchLoginAppsHistory}
      emptyText={t('logs.access.empty')}
      loadFailedText={t('logs.access.loadFailed')}
    />
  );
}
