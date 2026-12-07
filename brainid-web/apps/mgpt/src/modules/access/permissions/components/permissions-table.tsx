import {
  ChevronLeftIcon,
  ChevronRightIcon,
  KeyRoundIcon,
  PencilIcon,
  Trash2Icon
} from 'lucide-react';

import type { ResourceView } from '@brainid/api-client';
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

type PermissionsTableProps = {
  rows: ResourceView[];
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
  onEdit(resource: ResourceView): void;
  onDelete(resource: ResourceView): void;
};

export function PermissionsTable({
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
}: PermissionsTableProps) {
  const { t, locale } = useI18n();

  return (
    <>
      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>{t('permissions.columns.name')}</TableHead>
            <TableHead>{t('permissions.columns.code')}</TableHead>
            <TableHead>{t('permissions.columns.type')}</TableHead>
            <TableHead>{t('permissions.columns.path')}</TableHead>
            <TableHead>{t('permissions.columns.status')}</TableHead>
            <TableHead>{t('permissions.columns.updated')}</TableHead>
            <TableHead className="text-right">{t('permissions.columns.actions')}</TableHead>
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
                  t('permissions.empty')
                )}
              </TableCell>
            </TableRow>
          ) : (
            rows.map((resource) => (
              <TableRow key={resource.id}>
                <TableCell>
                  <div className="flex items-center gap-2">
                    <span className="grid size-8 shrink-0 place-items-center rounded-lg bg-brand-soft text-brand">
                      <KeyRoundIcon className="size-4" />
                    </span>
                    <div className="min-w-0">
                      <p className="truncate font-medium">{resource.resourceName}</p>
                      <p className="truncate text-xs text-muted-foreground">
                        {resource.description || resource.parentName || '—'}
                      </p>
                    </div>
                  </div>
                </TableCell>
                <TableCell className="font-mono text-xs">{resource.permission || '—'}</TableCell>
                <TableCell>
                  <Badge variant="outline" className="font-normal">
                    {resource.resourceType || '—'}
                  </Badge>
                </TableCell>
                <TableCell className="max-w-xs truncate text-muted-foreground">
                  {[resource.resourceAction, resource.resourceUrl].filter(Boolean).join(' ') || '—'}
                </TableCell>
                <TableCell>
                  <Badge
                    variant="outline"
                    className={
                      resource.status === STATUS_ACTIVE
                        ? 'border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
                        : 'border-transparent bg-muted text-muted-foreground'
                    }
                  >
                    {resource.status === STATUS_ACTIVE
                      ? t('permissions.status.active')
                      : t('permissions.status.disabled')}
                  </Badge>
                </TableCell>
                <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                  {formatDate(resource.modifiedDate, locale)}
                </TableCell>
                <TableCell>
                  <div className="flex justify-end gap-1">
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label={t('permissions.edit')}
                      onClick={() => onEdit(resource)}
                    >
                      <PencilIcon className="size-4" />
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label={t('permissions.delete')}
                      className="text-destructive hover:text-destructive"
                      onClick={() => onDelete(resource)}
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
          {t('permissions.pagination.summary', {
            page,
            totalPage: Math.max(totalPage, 1),
            total
          })}
        </p>
        <div className="flex items-center gap-2">
          <span className="text-xs text-muted-foreground">
            {t('permissions.pagination.pageSize')}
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
            {t('permissions.pagination.previous')}
          </Button>
          <Button
            type="button"
            variant="outline"
            size="sm"
            disabled={page >= Math.max(totalPage, 1) || loading}
            onClick={onNext}
          >
            {t('permissions.pagination.next')}
            <ChevronRightIcon className="size-3.5" />
          </Button>
        </div>
      </div>
    </>
  );
}
