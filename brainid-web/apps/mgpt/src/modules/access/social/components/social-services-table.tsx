import { ChevronLeftIcon, ChevronRightIcon, PencilIcon, Trash2Icon } from 'lucide-react';

import type { SocialProvider } from '@brainid/api-client';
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
import { PAGE_SIZES, STATUS_ACTIVE, socialProviderLabel } from '../model';

type SocialServicesTableProps = {
  rows: SocialProvider[];
  loading: boolean;
  failed: boolean;
  page: number;
  pageSize: number;
  total: number;
  totalPage: number;
  onRetry(): void;
  onEdit(provider: SocialProvider): void;
  onDelete(provider: SocialProvider): void;
  onPrevious(): void;
  onNext(): void;
  onPageSizeChange(size: number): void;
};

export function SocialServicesTable({
  rows,
  loading,
  failed,
  page,
  pageSize,
  total,
  totalPage,
  onRetry,
  onEdit,
  onDelete,
  onPrevious,
  onNext,
  onPageSizeChange
}: SocialServicesTableProps) {
  const { t, locale } = useI18n();

  return (
    <>
      <Table stickyLastColumn>
        <TableHeader>
          <TableRow>
            <TableHead>{t('socialServices.columns.service')}</TableHead>
            <TableHead>{t('socialServices.columns.clientId')}</TableHead>
            <TableHead>{t('socialServices.columns.display')}</TableHead>
            <TableHead>{t('socialServices.columns.scanCode')}</TableHead>
            <TableHead>{t('socialServices.columns.status')}</TableHead>
            <TableHead>{t('socialServices.columns.sort')}</TableHead>
            <TableHead>{t('socialServices.columns.updated')}</TableHead>
            <TableHead className="text-right">{t('socialServices.columns.actions')}</TableHead>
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
                  t('socialServices.empty')
                )}
              </TableCell>
            </TableRow>
          ) : (
            rows.map((provider) => (
              <TableRow key={provider.id}>
                <TableCell>
                  <div className="min-w-0 max-w-xs">
                    <p className="truncate font-medium">{provider.providerName || '—'}</p>
                    <p className="truncate font-mono text-xs text-muted-foreground">
                      {socialProviderLabel(provider.provider, t)}
                    </p>
                  </div>
                </TableCell>
                <TableCell className="max-w-xs truncate font-mono text-xs text-muted-foreground">
                  {provider.clientId || '—'}
                </TableCell>
                <TableCell>
                  <Badge
                    variant="outline"
                    className={
                      provider.display === 'true'
                        ? 'border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
                        : 'border-transparent bg-muted text-muted-foreground'
                    }
                  >
                    {provider.display === 'true'
                      ? t('socialServices.display.shown')
                      : t('socialServices.display.hidden')}
                  </Badge>
                </TableCell>
                <TableCell>
                  {provider.scanCode === 'true' ? (
                    <Badge
                      variant="outline"
                      className="border-transparent bg-sky-500/10 text-sky-600 dark:text-sky-400"
                    >
                      {t('socialServices.scanCode.on')}
                    </Badge>
                  ) : (
                    <span className="text-xs text-muted-foreground">—</span>
                  )}
                </TableCell>
                <TableCell>
                  <Badge
                    variant="outline"
                    className={
                      provider.status === STATUS_ACTIVE
                        ? 'border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
                        : 'border-transparent bg-muted text-muted-foreground'
                    }
                  >
                    {provider.status === STATUS_ACTIVE
                      ? t('socialServices.status.active')
                      : t('socialServices.status.disabled')}
                  </Badge>
                </TableCell>
                <TableCell className="text-sm text-muted-foreground">
                  {provider.sortIndex ?? '—'}
                </TableCell>
                <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                  {formatDate(provider.modifiedDate, locale)}
                </TableCell>
                <TableCell>
                  <div className="flex justify-end gap-1">
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label={t('socialServices.edit')}
                      onClick={() => onEdit(provider)}
                    >
                      <PencilIcon className="size-4" />
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label={t('socialServices.delete')}
                      className="text-destructive hover:text-destructive"
                      onClick={() => onDelete(provider)}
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
          {t('socialServices.pagination.summary', {
            page,
            totalPage: Math.max(totalPage, 1),
            total
          })}
        </p>
        <div className="flex items-center gap-2">
          <span className="text-xs text-muted-foreground">
            {t('socialServices.pagination.pageSize')}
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
            {t('socialServices.pagination.previous')}
          </Button>
          <Button
            type="button"
            variant="outline"
            size="sm"
            disabled={page >= Math.max(totalPage, 1) || loading}
            onClick={onNext}
          >
            {t('socialServices.pagination.next')}
            <ChevronRightIcon className="size-3.5" />
          </Button>
        </div>
      </div>
    </>
  );
}
