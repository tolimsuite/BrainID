import { useMemo } from 'react';

import type { SynchronizerHistory } from '@brainid/api-client';
import { Badge } from '@brainid/share-ui';

import {
  AuditLogList,
  AuditResultBadge,
  formatLogTime,
  type AuditLogColumn
} from '../../../components/audit-log';
import { useI18n } from '../../../i18n';
import { fetchSynchronizerHistory } from '../../../services/history';

const RESULT_OPTIONS: ReadonlyArray<{ value: string; labelKey: string }> = [
  { value: 'success', labelKey: 'logs.results.success' },
  { value: 'fail', labelKey: 'logs.results.fail' }
];

export function SynchronizerLogsPage() {
  const { t, locale } = useI18n();

  const resultOptions = useMemo(
    () => RESULT_OPTIONS.map((option) => ({ value: option.value, label: t(option.labelKey) })),
    [t]
  );

  const columns: AuditLogColumn<SynchronizerHistory>[] = [
    {
      key: 'synchronizer',
      header: t('logs.synchronizer.columns.synchronizer'),
      cell: (row) => (
        <div className="min-w-0 max-w-xs">
          <p className="truncate font-medium">{row.syncName || row.syncId || '—'}</p>
          {row.sessionId ? (
            <p className="truncate font-mono text-xs text-muted-foreground">{row.sessionId}</p>
          ) : null}
        </div>
      )
    },
    {
      key: 'object',
      header: t('logs.synchronizer.columns.object'),
      cell: (row) => (
        <div className="flex min-w-0 max-w-xs items-center gap-2">
          <p className="truncate font-medium">{row.objectName || '—'}</p>
          {row.objectType ? (
            <Badge variant="outline" className="font-normal">
              {row.objectType}
            </Badge>
          ) : null}
        </div>
      )
    },
    {
      key: 'result',
      header: t('logs.synchronizer.columns.result'),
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
      header: t('logs.synchronizer.columns.syncTime'),
      cell: (row) => (
        <span className="whitespace-nowrap text-xs text-muted-foreground">
          {formatLogTime(row.syncTime, locale)}
        </span>
      )
    }
  ];

  return (
    <AuditLogList<SynchronizerHistory>
      title={t('logs.synchronizer.title')}
      searchKey="objectName"
      searchPlaceholder={t('logs.synchronizer.searchPlaceholder')}
      resultOptions={resultOptions}
      columns={columns}
      rowKey={(row) => row.id ?? ''}
      fetchPage={fetchSynchronizerHistory}
      emptyText={t('logs.synchronizer.empty')}
      loadFailedText={t('logs.synchronizer.loadFailed')}
    />
  );
}
