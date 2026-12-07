import { PencilIcon, SendIcon, Trash2Icon } from 'lucide-react';

import {
  Button,
  Skeleton,
  StatusBadge,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow
} from '@brainid/share-ui';

import type { SiemTargetView } from '../../../../services/siem';
import { useI18n } from '../../../../i18n';
import { formatDate } from '../../../../utils/date';
import { STATUS_ACTIVE } from '../model';

type SiemTableProps = {
  rows: SiemTargetView[];
  loading: boolean;
  failed: boolean;
  onRetry(): void;
  onTest(target: SiemTargetView): void;
  onEdit(target: SiemTargetView): void;
  onDelete(target: SiemTargetView): void;
};

export function SiemTable({
  rows,
  loading,
  failed,
  onRetry,
  onTest,
  onEdit,
  onDelete
}: SiemTableProps) {
  const { t, locale } = useI18n();

  return (
    <Table stickyLastColumn>
      <TableHeader>
        <TableRow>
          <TableHead>{t('siem.columns.name')}</TableHead>
          <TableHead>{t('siem.columns.endpoint')}</TableHead>
          <TableHead>{t('siem.columns.format')}</TableHead>
          <TableHead>{t('siem.columns.facility')}</TableHead>
          <TableHead>{t('siem.columns.tls')}</TableHead>
          <TableHead>{t('siem.columns.status')}</TableHead>
          <TableHead>{t('siem.columns.createdDate')}</TableHead>
          <TableHead className="text-right">{t('siem.columns.actions')}</TableHead>
        </TableRow>
      </TableHeader>
      <TableBody>
        {loading ? (
          Array.from({ length: 5 }).map((_, index) => (
            <TableRow key={`skeleton-${index}`}>
              <TableCell colSpan={8}>
                <Skeleton className="h-5 w-full" />
              </TableCell>
            </TableRow>
          ))
        ) : rows.length === 0 ? (
          <TableRow>
            <TableCell colSpan={8} className="py-10 text-center text-sm text-muted-foreground">
              {failed ? (
                <Button type="button" variant="outline" size="sm" onClick={onRetry}>
                  {t('common.retry')}
                </Button>
              ) : (
                t('siem.empty')
              )}
            </TableCell>
          </TableRow>
        ) : (
          rows.map((target) => (
            <TableRow key={target.id}>
              <TableCell>
                <p className="truncate font-medium">{target.name}</p>
              </TableCell>
              <TableCell className="font-mono text-xs text-muted-foreground">
                {target.protocol.toLowerCase()}://{target.host}:{target.port}
              </TableCell>
              <TableCell>
                <StatusBadge tone="info">{target.format}</StatusBadge>
              </TableCell>
              <TableCell className="text-muted-foreground">{target.facility}</TableCell>
              <TableCell className="text-muted-foreground">
                {target.tls ? t('siem.tls.enabled') : t('siem.tls.disabled')}
              </TableCell>
              <TableCell>
                <StatusBadge tone={target.status === STATUS_ACTIVE ? 'success' : 'neutral'}>
                  {target.status === STATUS_ACTIVE
                    ? t('siem.status.active')
                    : t('siem.status.disabled')}
                </StatusBadge>
              </TableCell>
              <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                {formatDate(target.createdDate, locale)}
              </TableCell>
              <TableCell>
                <div className="flex justify-end gap-1">
                  <Button
                    type="button"
                    variant="ghost"
                    size="icon-sm"
                    aria-label={t('siem.test.action')}
                    onClick={() => onTest(target)}
                  >
                    <SendIcon className="size-4" />
                  </Button>
                  <Button
                    type="button"
                    variant="ghost"
                    size="icon-sm"
                    aria-label={t('siem.edit')}
                    onClick={() => onEdit(target)}
                  >
                    <PencilIcon className="size-4" />
                  </Button>
                  <Button
                    type="button"
                    variant="ghost"
                    size="icon-sm"
                    aria-label={t('siem.delete')}
                    className="text-destructive hover:text-destructive"
                    onClick={() => onDelete(target)}
                  >
                    <Trash2Icon className="size-4" />
                  </Button>
                </div>
              </TableCell>
            </TableRow>
          ))
        )}
      </TableBody>
    </Table>
  );
}
