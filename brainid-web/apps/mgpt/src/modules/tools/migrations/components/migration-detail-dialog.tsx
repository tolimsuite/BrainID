import { useMemo } from 'react';

import {
  Badge,
  Button,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Skeleton,
  StatusBadge
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { MigrationJobDetailView } from '../../../../services/migrations';
import { mappingEntries, statusTone } from '../model';

type MigrationDetailDialogProps = {
  open: boolean;
  detail: MigrationJobDetailView | null;
  loading: boolean;
  onClose(): void;
};

export function MigrationDetailDialog({
  open,
  detail,
  loading,
  onClose
}: MigrationDetailDialogProps) {
  const { t } = useI18n();

  const entries = useMemo(() => mappingEntries(detail?.mapping), [detail]);

  return (
    <Dialog
      open={open}
      onOpenChange={(next) => {
        if (!next) {
          onClose();
        }
      }}
    >
      <DialogContent className="sm:max-w-2xl">
        <DialogHeader>
          <DialogTitle>{detail?.name ?? t('migrations.detail.title')}</DialogTitle>
          <DialogDescription>{t('migrations.detail.description')}</DialogDescription>
        </DialogHeader>
        {loading ? (
          <Skeleton className="h-40 w-full" />
        ) : detail ? (
          <div className="space-y-4">
            <div className="flex flex-wrap items-center gap-2">
              <Badge variant="outline">{detail.sourceType}</Badge>
              <StatusBadge tone={statusTone(detail.status)}>
                {t(`migrations.status.${detail.status.toLowerCase()}`)}
              </StatusBadge>
              {detail.dryRun ? (
                <Badge variant="outline">{t('migrations.dryRunBadge')}</Badge>
              ) : null}
            </div>
            <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
              {[
                ['total', detail.summary?.total ?? 0],
                ['succeeded', detail.summary?.succeeded ?? 0],
                ['skipped', detail.summary?.skipped ?? 0],
                ['failed', detail.summary?.failed ?? 0]
              ].map(([key, value]) => (
                <div key={String(key)} className="rounded-lg border p-3">
                  <p className="text-xs text-muted-foreground">
                    {t(`migrations.detail.summary.${key}`)}
                  </p>
                  <p className="font-heading text-lg font-semibold">{value}</p>
                </div>
              ))}
            </div>
            {detail.summary?.messages?.length ? (
              <div>
                <p className="mb-1 text-sm font-medium">{t('migrations.detail.messages')}</p>
                <div className="max-h-32 overflow-y-auto rounded-lg border bg-muted/20 p-2 text-xs text-muted-foreground">
                  {detail.summary.messages.map((message, index) => (
                    <p key={`${index}-${message}`}>{message}</p>
                  ))}
                </div>
              </div>
            ) : null}
            <div className="grid gap-3 sm:grid-cols-2">
              <div className="rounded-lg border p-3 text-xs">
                <p className="mb-1 text-sm font-medium">{t('migrations.detail.source')}</p>
                {detail.source ? (
                  <div className="space-y-1 text-muted-foreground">
                    {detail.source.fileName ? <p>{detail.source.fileName}</p> : null}
                    {detail.source.url ? <p className="break-all">{detail.source.url}</p> : null}
                    {detail.source.driverClass ? <p>{detail.source.driverClass}</p> : null}
                    {detail.source.username ? <p>{detail.source.username}</p> : null}
                    {detail.source.query ? (
                      <p className="break-all font-mono">{detail.source.query}</p>
                    ) : null}
                  </div>
                ) : (
                  <p className="text-muted-foreground">—</p>
                )}
              </div>
              <div className="rounded-lg border p-3 text-xs">
                <p className="mb-1 text-sm font-medium">{t('migrations.detail.mapping')}</p>
                {entries.length ? (
                  <div className="max-h-32 space-y-1 overflow-y-auto text-muted-foreground">
                    {entries.map((entry) => (
                      <p key={`${entry.section}-${entry.target}`} className="font-mono">
                        {entry.section}.{entry.target} ← {entry.source}
                      </p>
                    ))}
                  </div>
                ) : (
                  <p className="text-muted-foreground">—</p>
                )}
              </div>
            </div>
          </div>
        ) : null}
        <DialogFooter>
          <Button type="button" variant="outline" onClick={onClose}>
            {t('migrations.detail.close')}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
