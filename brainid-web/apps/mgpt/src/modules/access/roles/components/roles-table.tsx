import { ChevronLeftIcon, ChevronRightIcon, PencilIcon, Trash2Icon, UsersIcon } from 'lucide-react';

import type { RoleView } from '@brainid/api-client';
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

type RolesTableProps = {
  rows: RoleView[];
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
  onOpenMembers(role: RoleView): void;
  onEdit(role: RoleView): void;
  onDelete(role: RoleView): void;
};

export function RolesTable({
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
  onOpenMembers,
  onEdit,
  onDelete
}: RolesTableProps) {
  const { t, locale } = useI18n();

  return (
    <>
      <Table stickyLastColumn>
        <TableHeader>
          <TableRow>
            <TableHead>{t('roles.columns.name')}</TableHead>
            <TableHead>{t('roles.columns.code')}</TableHead>
            <TableHead>{t('roles.columns.description')}</TableHead>
            <TableHead>{t('roles.columns.status')}</TableHead>
            <TableHead>{t('roles.columns.updated')}</TableHead>
            <TableHead className="text-right">{t('roles.columns.actions')}</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {loading ? (
            Array.from({ length: 5 }).map((_, index) => (
              <TableRow key={`skeleton-${index}`}>
                <TableCell colSpan={6}>
                  <Skeleton className="h-5 w-full" />
                </TableCell>
              </TableRow>
            ))
          ) : rows.length === 0 ? (
            <TableRow>
              <TableCell colSpan={6} className="py-10 text-center text-sm text-muted-foreground">
                {failed ? (
                  <Button type="button" variant="outline" size="sm" onClick={onRetry}>
                    {t('common.retry')}
                  </Button>
                ) : (
                  t('roles.empty')
                )}
              </TableCell>
            </TableRow>
          ) : (
            rows.map((role) => (
              <TableRow key={role.id}>
                <TableCell>
                  <div className="min-w-0">
                    <p className="truncate font-medium">{role.roleName}</p>
                    {role.isdefault === 1 ? (
                      <p className="text-xs text-muted-foreground">{t('roles.defaultRole')}</p>
                    ) : null}
                  </div>
                </TableCell>
                <TableCell className="font-mono text-xs">{role.roleCode || '—'}</TableCell>
                <TableCell className="max-w-xs truncate text-muted-foreground">
                  {role.description || '—'}
                </TableCell>
                <TableCell>
                  <Badge
                    variant="outline"
                    className={
                      role.status === STATUS_ACTIVE
                        ? 'border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
                        : 'border-transparent bg-muted text-muted-foreground'
                    }
                  >
                    {role.status === STATUS_ACTIVE
                      ? t('roles.status.active')
                      : t('roles.status.disabled')}
                  </Badge>
                </TableCell>
                <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                  {formatDate(role.modifiedDate, locale)}
                </TableCell>
                <TableCell>
                  <div className="flex justify-end gap-1">
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label={t('roles.members.title')}
                      onClick={() => onOpenMembers(role)}
                    >
                      <UsersIcon className="size-4" />
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label={t('roles.edit')}
                      onClick={() => onEdit(role)}
                    >
                      <PencilIcon className="size-4" />
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label={t('roles.delete')}
                      className="text-destructive hover:text-destructive"
                      onClick={() => onDelete(role)}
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
          {t('roles.pagination.summary', {
            page,
            totalPage: Math.max(totalPage, 1),
            total
          })}
        </p>
        <div className="flex items-center gap-2">
          <span className="text-xs text-muted-foreground">{t('roles.pagination.pageSize')}</span>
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
            {t('roles.pagination.previous')}
          </Button>
          <Button
            type="button"
            variant="outline"
            size="sm"
            disabled={page >= Math.max(totalPage, 1) || loading}
            onClick={onNext}
          >
            {t('roles.pagination.next')}
            <ChevronRightIcon className="size-3.5" />
          </Button>
        </div>
      </div>
    </>
  );
}
