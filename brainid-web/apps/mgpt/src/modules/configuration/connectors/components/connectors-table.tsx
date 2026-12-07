import { ChevronLeftIcon, ChevronRightIcon, PencilIcon, Trash2Icon } from 'lucide-react';

import type { Connector } from '@brainid/api-client';
import {
  Badge,
  Button,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
  Skeleton,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { formatDate } from '../../../../utils/date';
import { PAGE_SIZES, STATUS_ACTIVE } from '../model';

type ConnectorsTableProps = {
  rows: Connector[];
  loading: boolean;
  failed: boolean;
  page: number;
  pageSize: number;
  total: number;
  totalPage: number;
  onRetry(): void;
  onPrevious(): void;
  onNext(): void;
  onPageSizeChange(size: number): void;
  onEdit(connector: Connector): void;
  onDelete(connector: Connector): void;
};

export function ConnectorsTable({
  rows,
  loading,
  failed,
  page,
  pageSize,
  total,
  totalPage,
  onRetry,
  onPrevious,
  onNext,
  onPageSizeChange,
  onEdit,
  onDelete
}: ConnectorsTableProps) {
  const { t, locale } = useI18n();

  return (
    <>
      <Table stickyLastColumn>
        <TableHeader>
          <TableRow>
            <TableHead>{t('connectors.columns.name')}</TableHead>
            <TableHead>{t('connectors.columns.providerUrl')}</TableHead>
            <TableHead>{t('connectors.columns.principal')}</TableHead>
            <TableHead>{t('connectors.columns.justInTime')}</TableHead>
            <TableHead>{t('connectors.columns.scheduler')}</TableHead>
            <TableHead>{t('connectors.columns.status')}</TableHead>
            <TableHead>{t('connectors.columns.updated')}</TableHead>
            <TableHead className="text-right">{t('connectors.columns.actions')}</TableHead>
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
                  t('connectors.empty')
                )}
              </TableCell>
            </TableRow>
          ) : (
            rows.map((connector) => (
              <TableRow key={connector.id}>
                <TableCell>
                  <div className="min-w-0 max-w-xs">
                    <p className="truncate font-medium">{connector.connName || '—'}</p>
                    <p className="truncate text-xs text-muted-foreground">
                      {connector.description || '—'}
                    </p>
                  </div>
                </TableCell>
                <TableCell className="max-w-xs truncate font-mono text-xs text-muted-foreground">
                  {connector.providerUrl || '—'}
                </TableCell>
                <TableCell className="whitespace-nowrap font-mono text-xs">
                  {connector.principal || '—'}
                </TableCell>
                <TableCell>
                  <Badge
                    variant="outline"
                    className={
                      connector.justInTime === 1
                        ? 'border-transparent bg-sky-500/10 text-sky-600 dark:text-sky-400'
                        : 'border-transparent bg-muted text-muted-foreground'
                    }
                  >
                    {connector.justInTime === 1
                      ? t('connectors.justInTime.on')
                      : t('connectors.justInTime.off')}
                  </Badge>
                </TableCell>
                <TableCell className="whitespace-nowrap font-mono text-xs text-muted-foreground">
                  {connector.scheduler || '—'}
                </TableCell>
                <TableCell>
                  <Badge
                    variant="outline"
                    className={
                      connector.status === STATUS_ACTIVE
                        ? 'border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
                        : 'border-transparent bg-muted text-muted-foreground'
                    }
                  >
                    {connector.status === STATUS_ACTIVE
                      ? t('connectors.status.active')
                      : t('connectors.status.disabled')}
                  </Badge>
                </TableCell>
                <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                  {formatDate(connector.modifiedDate, locale)}
                </TableCell>
                <TableCell>
                  <div className="flex justify-end gap-1">
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label={t('connectors.edit')}
                      onClick={() => onEdit(connector)}
                    >
                      <PencilIcon className="size-4" />
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label={t('connectors.delete')}
                      className="text-destructive hover:text-destructive"
                      onClick={() => onDelete(connector)}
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

      <div className="flex flex-wrap items-center justify-between gap-3 border-t bg-muted/20 px-3 py-2">
        <p className="text-xs text-muted-foreground">
          {t('connectors.pagination.summary', {
            page,
            totalPage: Math.max(totalPage, 1),
            total
          })}
        </p>
        <div className="flex items-center gap-2">
          <span className="text-xs text-muted-foreground">
            {t('connectors.pagination.pageSize')}
          </span>
          <Select
            value={String(pageSize)}
            onValueChange={(value) => {
              if (!value) {
                return;
              }
              onPageSizeChange(Number(value));
            }}
            items={PAGE_SIZES.map((size) => ({ value: String(size), label: String(size) }))}
          >
            <SelectTrigger size="sm" className="w-20">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              {PAGE_SIZES.map((size) => (
                <SelectItem key={size} value={String(size)}>
                  {size}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
          <Button
            type="button"
            variant="outline"
            size="sm"
            disabled={page <= 1 || loading}
            onClick={onPrevious}
          >
            <ChevronLeftIcon className="size-3.5" />
            {t('connectors.pagination.previous')}
          </Button>
          <Button
            type="button"
            variant="outline"
            size="sm"
            disabled={page >= Math.max(totalPage, 1) || loading}
            onClick={onNext}
          >
            {t('connectors.pagination.next')}
            <ChevronRightIcon className="size-3.5" />
          </Button>
        </div>
      </div>
    </>
  );
}
