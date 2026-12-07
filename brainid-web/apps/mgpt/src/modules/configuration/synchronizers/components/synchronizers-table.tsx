import { ChevronLeftIcon, ChevronRightIcon, PencilIcon, PlayIcon, Trash2Icon } from 'lucide-react';

import type { Synchronizer } from '@brainid/api-client';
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
import { STATUS_ACTIVE } from '../synchronizer-form';

const PAGE_SIZES = [10, 20, 50];

type Option = { value: string; label: string };

type SynchronizersTableProps = {
  rows: Synchronizer[];
  loading: boolean;
  failed: boolean;
  sourceTypeItems: Option[];
  page: number;
  pageSize: number;
  total: number;
  totalPage: number;
  onRetry(): void;
  onPrevious(): void;
  onNext(): void;
  onPageSizeChange(size: number): void;
  onRun(synchronizer: Synchronizer): void;
  onEdit(synchronizer: Synchronizer): void;
  onDelete(synchronizer: Synchronizer): void;
};

export function SynchronizersTable({
  rows,
  loading,
  failed,
  sourceTypeItems,
  page,
  pageSize,
  total,
  totalPage,
  onRetry,
  onPrevious,
  onNext,
  onPageSizeChange,
  onRun,
  onEdit,
  onDelete
}: SynchronizersTableProps) {
  const { t, locale } = useI18n();

  function sourceTypeLabel(value: string | undefined): string {
    if (!value) {
      return '—';
    }
    return sourceTypeItems.find((item) => item.value === value)?.label ?? value;
  }

  return (
    <>
      <Table stickyLastColumn>
        <TableHeader>
          <TableRow>
            <TableHead>{t('synchronizers.columns.name')}</TableHead>
            <TableHead>{t('synchronizers.columns.sourceType')}</TableHead>
            <TableHead>{t('synchronizers.columns.service')}</TableHead>
            <TableHead>{t('synchronizers.columns.scheduler')}</TableHead>
            <TableHead>{t('synchronizers.columns.status')}</TableHead>
            <TableHead>{t('synchronizers.columns.updated')}</TableHead>
            <TableHead className="text-right">{t('synchronizers.columns.actions')}</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {loading ? (
            Array.from({ length: 5 }).map((_, index) => (
              <TableRow key={`skeleton-${index}`}>
                <TableCell colSpan={7}>
                  <Skeleton className="h-5 w-full" />
                </TableCell>
              </TableRow>
            ))
          ) : rows.length === 0 ? (
            <TableRow>
              <TableCell colSpan={7} className="py-10 text-center text-sm text-muted-foreground">
                {failed ? (
                  <Button type="button" variant="outline" size="sm" onClick={onRetry}>
                    {t('common.retry')}
                  </Button>
                ) : (
                  t('synchronizers.empty')
                )}
              </TableCell>
            </TableRow>
          ) : (
            rows.map((synchronizer) => (
              <TableRow key={synchronizer.id}>
                <TableCell>
                  <div className="min-w-0 max-w-xs">
                    <p className="truncate font-medium">{synchronizer.name || '—'}</p>
                    <p className="truncate text-xs text-muted-foreground">
                      {synchronizer.description || '—'}
                    </p>
                  </div>
                </TableCell>
                <TableCell>
                  <Badge variant="outline" className="font-normal">
                    {sourceTypeLabel(synchronizer.sourceType)}
                  </Badge>
                </TableCell>
                <TableCell className="font-mono text-xs">{synchronizer.service || '—'}</TableCell>
                <TableCell className="whitespace-nowrap font-mono text-xs text-muted-foreground">
                  {synchronizer.scheduler || '—'}
                </TableCell>
                <TableCell>
                  <Badge
                    variant="outline"
                    className={
                      synchronizer.status === STATUS_ACTIVE
                        ? 'border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
                        : 'border-transparent bg-muted text-muted-foreground'
                    }
                  >
                    {synchronizer.status === STATUS_ACTIVE
                      ? t('synchronizers.status.active')
                      : t('synchronizers.status.disabled')}
                  </Badge>
                </TableCell>
                <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                  {formatDate(synchronizer.modifiedDate, locale)}
                </TableCell>
                <TableCell>
                  <div className="flex justify-end gap-1">
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label={t('synchronizers.run')}
                      disabled={synchronizer.status !== STATUS_ACTIVE}
                      onClick={() => onRun(synchronizer)}
                    >
                      <PlayIcon className="size-4" />
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label={t('synchronizers.edit')}
                      onClick={() => onEdit(synchronizer)}
                    >
                      <PencilIcon className="size-4" />
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label={t('synchronizers.delete')}
                      className="text-destructive hover:text-destructive"
                      onClick={() => onDelete(synchronizer)}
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
          {t('synchronizers.pagination.summary', {
            page,
            totalPage: Math.max(totalPage, 1),
            total
          })}
        </p>
        <div className="flex items-center gap-2">
          <span className="text-xs text-muted-foreground">
            {t('synchronizers.pagination.pageSize')}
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
            {t('synchronizers.pagination.previous')}
          </Button>
          <Button
            type="button"
            variant="outline"
            size="sm"
            disabled={page >= Math.max(totalPage, 1) || loading}
            onClick={onNext}
          >
            {t('synchronizers.pagination.next')}
            <ChevronRightIcon className="size-3.5" />
          </Button>
        </div>
      </div>
    </>
  );
}
