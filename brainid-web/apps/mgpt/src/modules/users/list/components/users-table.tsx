import {
  ChevronLeftIcon,
  ChevronRightIcon,
  LogInIcon,
  PencilIcon,
  PowerIcon,
  PowerOffIcon,
  TagIcon,
  Trash2Icon
} from 'lucide-react';

import type { UserView } from '@brainid/api-client';
import {
  Badge,
  Button,
  Checkbox,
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
import { organizationNameOf, STATUS_ACTIVE, STATUS_DISABLED } from '../user-form';

const PAGE_SIZES = [10, 20, 50];

type UsersTableProps = {
  rows: UserView[];
  loading: boolean;
  failed: boolean;
  selectedIds: Set<string>;
  selectedCount: number;
  allSelected: boolean;
  someSelected: boolean;
  bulkAction: boolean;
  page: number;
  pageSize: number;
  total: number;
  totalPage: number;
  onToggleSelection(id: string | undefined, checked: boolean): void;
  onToggleAll(checked: boolean): void;
  onBulkStatus(status: number): void;
  onOpenBulkDelete(): void;
  onClearSelection(): void;
  onRetry(): void;
  onPrevious(): void;
  onNext(): void;
  onPageSizeChange(size: number): void;
  onManageTags(user: UserView): void;
  onImpersonate(user: UserView): void;
  onEdit(user: UserView): void;
  onDelete(user: UserView): void;
};

export function UsersTable({
  rows,
  loading,
  failed,
  selectedIds,
  selectedCount,
  allSelected,
  someSelected,
  bulkAction,
  page,
  pageSize,
  total,
  totalPage,
  onToggleSelection,
  onToggleAll,
  onBulkStatus,
  onOpenBulkDelete,
  onClearSelection,
  onRetry,
  onPrevious,
  onNext,
  onPageSizeChange,
  onManageTags,
  onImpersonate,
  onEdit,
  onDelete
}: UsersTableProps) {
  const { t, locale } = useI18n();

  return (
    <>
      {selectedCount > 0 ? (
        <div className="flex flex-wrap items-center gap-2 border-b bg-muted/30 px-3 py-2">
          <span className="text-xs text-muted-foreground">
            {t('users.selected', { count: selectedCount })}
          </span>
          <Button
            type="button"
            variant="outline"
            size="sm"
            disabled={bulkAction}
            onClick={() => onBulkStatus(STATUS_ACTIVE)}
          >
            <PowerIcon className="size-3.5" />
            {t('users.bulkEnable')}
          </Button>
          <Button
            type="button"
            variant="outline"
            size="sm"
            disabled={bulkAction}
            onClick={() => onBulkStatus(STATUS_DISABLED)}
          >
            <PowerOffIcon className="size-3.5" />
            {t('users.bulkDisable')}
          </Button>
          <Button
            type="button"
            variant="destructive"
            size="sm"
            disabled={bulkAction}
            onClick={onOpenBulkDelete}
          >
            <Trash2Icon className="size-3.5" />
            {t('users.bulkDelete')}
          </Button>
          <Button
            type="button"
            variant="ghost"
            size="sm"
            disabled={bulkAction}
            onClick={onClearSelection}
          >
            {t('users.clearSelection')}
          </Button>
        </div>
      ) : null}

      <Table stickyLastColumn>
        <TableHeader>
          <TableRow>
            <TableHead className="w-10">
              <Checkbox
                checked={allSelected ? true : someSelected ? 'indeterminate' : false}
                onCheckedChange={(value) => onToggleAll(value === true)}
                aria-label={t('users.selectAll')}
              />
            </TableHead>
            <TableHead>{t('users.columns.user')}</TableHead>
            <TableHead>{t('users.columns.email')}</TableHead>
            <TableHead>{t('users.columns.mobile')}</TableHead>
            <TableHead>{t('users.columns.organization')}</TableHead>
            <TableHead>{t('users.columns.type')}</TableHead>
            <TableHead>{t('users.columns.status')}</TableHead>
            <TableHead>{t('users.columns.lastLogin')}</TableHead>
            <TableHead className="text-right">{t('users.columns.actions')}</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {loading ? (
            Array.from({ length: 5 }).map((_, index) => (
              <TableRow key={`skeleton-${index}`}>
                <TableCell colSpan={9}>
                  <Skeleton className="h-5 w-full" />
                </TableCell>
              </TableRow>
            ))
          ) : rows.length === 0 ? (
            <TableRow>
              <TableCell colSpan={9} className="py-10 text-center text-sm text-muted-foreground">
                {failed ? (
                  <Button type="button" variant="outline" size="sm" onClick={onRetry}>
                    {t('common.retry')}
                  </Button>
                ) : (
                  t('users.empty')
                )}
              </TableCell>
            </TableRow>
          ) : (
            rows.map((user) => (
              <TableRow key={user.id}>
                <TableCell>
                  <Checkbox
                    checked={Boolean(user.id && selectedIds.has(user.id))}
                    onCheckedChange={(value) => onToggleSelection(user.id, value === true)}
                    aria-label={t('users.selectUser', {
                      name: user.displayName || user.username || ''
                    })}
                  />
                </TableCell>
                <TableCell>
                  <div className="min-w-0">
                    <p className="truncate font-medium">{user.displayName || user.username}</p>
                    <p className="truncate text-xs text-muted-foreground">{user.username}</p>
                  </div>
                </TableCell>
                <TableCell className="text-muted-foreground">{user.email || '—'}</TableCell>
                <TableCell className="text-muted-foreground">{user.mobile || '—'}</TableCell>
                <TableCell className="text-muted-foreground">
                  {organizationNameOf(user) || t('users.editor.unassigned')}
                </TableCell>
                <TableCell className="text-muted-foreground">{user.userType || '—'}</TableCell>
                <TableCell>
                  <Badge
                    variant="outline"
                    className={
                      user.status === STATUS_ACTIVE
                        ? 'border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
                        : 'border-transparent bg-muted text-muted-foreground'
                    }
                  >
                    {user.status === STATUS_ACTIVE
                      ? t('users.status.active')
                      : t('users.status.disabled')}
                  </Badge>
                </TableCell>
                <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                  {formatDate(user.lastLoginTime, locale)}
                </TableCell>
                <TableCell>
                  <div className="flex justify-end gap-1">
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label={t('users.manageTags')}
                      onClick={() => onManageTags(user)}
                    >
                      <TagIcon className="size-4" />
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label={t('users.impersonation.actionLabel', {
                        name: user.displayName || user.username || ''
                      })}
                      onClick={() => onImpersonate(user)}
                    >
                      <LogInIcon className="size-4" />
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label={t('users.edit')}
                      onClick={() => onEdit(user)}
                    >
                      <PencilIcon className="size-4" />
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label={t('users.delete')}
                      className="text-destructive hover:text-destructive"
                      onClick={() => onDelete(user)}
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
          {t('users.pagination.summary', {
            page,
            totalPage: Math.max(totalPage, 1),
            total
          })}
        </p>
        <div className="flex items-center gap-2">
          <span className="text-xs text-muted-foreground">{t('users.pagination.pageSize')}</span>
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
            <SelectTrigger size="sm" className="w-20" aria-label={t('users.pagination.pageSize')}>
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
            {t('users.pagination.previous')}
          </Button>
          <Button
            type="button"
            variant="outline"
            size="sm"
            disabled={page >= Math.max(totalPage, 1) || loading}
            onClick={onNext}
          >
            {t('users.pagination.next')}
            <ChevronRightIcon className="size-3.5" />
          </Button>
        </div>
      </div>
    </>
  );
}
