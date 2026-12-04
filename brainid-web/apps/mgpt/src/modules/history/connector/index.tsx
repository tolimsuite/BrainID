import { useMemo } from 'react';

import type { ConnectorHistory } from '@brainid/api-client';
import { Badge } from '@brainid/share-ui';

import {
  AuditLogList,
  AuditResultBadge,
  formatLogTime,
  type AuditLogColumn
} from '../../../components/audit-log';
import { useI18n } from '../../../i18n';
import { fetchConnectorHistory } from '../../../services/history';

const RESULT_OPTIONS: ReadonlyArray<{ value: string; labelKey: string }> = [
  { value: 'success', labelKey: 'logs.results.success' },
  { value: 'fail', labelKey: 'logs.results.fail' }
];

export function ConnectorLogsPage() {
  const { t, locale } = useI18n();

  const resultOptions = useMemo(
    () => RESULT_OPTIONS.map((option) => ({ value: option.value, label: t(option.labelKey) })),
    [t]
  );

  const columns: AuditLogColumn<ConnectorHistory>[] = [
    {
      key: 'connector',
      header: t('logs.connector.columns.connector'),
      cell: (row) => <span className="font-medium">{row.conName || row.sourceName || '—'}</span>
    },
    {
      key: 'topic',
      header: t('logs.connector.columns.topic'),
      cell: (row) => (
        <div className="flex min-w-0 items-center gap-2">
          <span className="truncate text-sm">{row.topic || '—'}</span>
          {row.actionType ? (
            <Badge variant="outline" className="font-normal">
              {row.actionType}
            </Badge>
          ) : null}
        </div>
      )
    },
    {
      key: 'object',
      header: t('logs.connector.columns.object'),
      cell: (row) => (
        <div className="min-w-0 max-w-xs">
          <p className="truncate">{row.objectName || '—'}</p>
          {row.sourceName ? (
            <p className="truncate text-xs text-muted-foreground">{row.sourceName}</p>
          ) : null}
        </div>
      )
    },
    {
      key: 'description',
      header: t('logs.connector.columns.description'),
      cell: (row) => (
        <span className="block max-w-xs truncate text-sm text-muted-foreground">
          {row.description || '—'}
        </span>
      )
    },
    {
      key: 'result',
      header: t('logs.connector.columns.result'),
      cell: (row) => (
        <AuditResultBadge
          value={row.result}
          successText={t('logs.results.success')}
          failText={t('logs.results.fail')}
        />
      )
    },
    {
      key: 'syncTime',
      header: t('logs.connector.columns.syncTime'),
      cell: (row) => (
        <span className="whitespace-nowrap text-xs text-muted-foreground">
          {formatLogTime(row.syncTime, locale)}
        </span>
      )
    }
  ];

  return (
    <AuditLogList<ConnectorHistory>
      title={t('logs.connector.title')}
      searchKey="objectName"
      searchPlaceholder={t('logs.connector.searchPlaceholder')}
      resultOptions={resultOptions}
      columns={columns}
      rowKey={(row) => row.id ?? ''}
      fetchPage={fetchConnectorHistory}
      emptyText={t('logs.connector.empty')}
      loadFailedText={t('logs.connector.loadFailed')}
    />
  );
}
