import { useState } from 'react';

import { EyeIcon } from 'lucide-react';

import type { SystemLog } from '@brainid/api-client';
import {
  Badge,
  Button,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle
} from '@brainid/share-ui';

import {
  AuditLogList,
  AuditResultBadge,
  formatLogTime,
  type AuditLogColumn
} from '../../../components/audit-log';
import { useI18n } from '../../../i18n';
import { fetchSystemLogs } from '../../../services/history';

function prettyJson(value: string | undefined): string {
  if (!value) {
    return '';
  }
  try {
    return JSON.stringify(JSON.parse(value), null, 2);
  } catch {
    return value;
  }
}

export function SystemLogsPage() {
  const { t, locale } = useI18n();
  const [detail, setDetail] = useState<SystemLog | null>(null);

  const columns: AuditLogColumn<SystemLog>[] = [
    {
      key: 'operator',
      header: t('logs.system.columns.operator'),
      cell: (row) => (
        <div className="min-w-0 max-w-xs">
          <p className="truncate font-medium">{row.displayName || row.username || '—'}</p>
          <p className="truncate text-xs text-muted-foreground">{row.username || '—'}</p>
        </div>
      )
    },
    {
      key: 'topic',
      header: t('logs.system.columns.topic'),
      cell: (row) => (
        <Badge variant="outline" className="font-normal">
          {row.topic || '—'}
        </Badge>
      )
    },
    {
      key: 'message',
      header: t('logs.system.columns.message'),
      cell: (row) => <span className="block max-w-xs truncate text-sm">{row.message || '—'}</span>
    },
    {
      key: 'action',
      header: t('logs.system.columns.action'),
      cell: (row) => (
        <Badge variant="outline" className="font-normal">
          {row.messageAction || '—'}
        </Badge>
      )
    },
    {
      key: 'result',
      header: t('logs.system.columns.result'),
      cell: (row) => (
        <AuditResultBadge
          value={row.messageResult}
          successText={t('logs.results.success')}
          failText={t('logs.results.fail')}
        />
      )
    },
    {
      key: 'executeTime',
      header: t('logs.system.columns.executeTime'),
      cell: (row) => (
        <span className="whitespace-nowrap text-xs text-muted-foreground">
          {formatLogTime(row.executeTime, locale)}
        </span>
      )
    },
    {
      key: 'detail',
      header: <span className="sr-only">{t('logs.system.columns.detail')}</span>,
      headClassName: 'text-right',
      cell: (row) => (
        <div className="flex justify-end">
          <Button
            type="button"
            variant="ghost"
            size="icon-sm"
            aria-label={t('logs.system.detail')}
            onClick={() => setDetail(row)}
          >
            <EyeIcon className="size-4" />
          </Button>
        </div>
      )
    }
  ];

  return (
    <>
      <AuditLogList<SystemLog>
        title={t('logs.system.title')}
        searchKey="username"
        searchPlaceholder={t('logs.system.searchPlaceholder')}
        dateRange={false}
        columns={columns}
        rowKey={(row) => row.id ?? ''}
        fetchPage={fetchSystemLogs}
        emptyText={t('logs.system.empty')}
        loadFailedText={t('logs.system.loadFailed')}
      />

      <Dialog
        open={Boolean(detail)}
        onOpenChange={(open) => {
          if (!open) {
            setDetail(null);
          }
        }}
      >
        <DialogContent className="sm:max-w-2xl">
          <DialogHeader>
            <DialogTitle>{t('logs.system.detailTitle')}</DialogTitle>
            <DialogDescription>
              {detail?.displayName || detail?.username || '—'}
              {detail?.message ? ` · ${detail.message}` : ''}
            </DialogDescription>
          </DialogHeader>
          <pre className="max-h-80 overflow-auto overscroll-contain rounded-lg bg-muted/40 p-3 font-mono text-xs whitespace-pre-wrap">
            {prettyJson(detail?.jsonCotent) || t('logs.system.noDetail')}
          </pre>
        </DialogContent>
      </Dialog>
    </>
  );
}
