import { PencilIcon, Trash2Icon, UsersIcon } from 'lucide-react';

import type { GroupView } from '@brainid/api-client';
import {
  Badge,
  Button,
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
import { STATUS_ACTIVE } from '../model';

interface GroupTableProps {
  rows: GroupView[];
  loading: boolean;
  failed: boolean;
  onRetry: () => void;
  onManageMembers: (group: GroupView) => void;
  onEdit: (group: GroupView) => void;
  onDelete: (group: GroupView) => void;
}

export function GroupTable({
  rows,
  loading,
  failed,
  onRetry,
  onManageMembers,
  onEdit,
  onDelete
}: GroupTableProps) {
  const { t, locale } = useI18n();

  return (
    <Table stickyLastColumn>
      <TableHeader>
        <TableRow>
          <TableHead>{t('groups.columns.name')}</TableHead>
          <TableHead>{t('groups.columns.code')}</TableHead>
          <TableHead>{t('groups.columns.category')}</TableHead>
          <TableHead>{t('groups.columns.description')}</TableHead>
          <TableHead>{t('groups.columns.status')}</TableHead>
          <TableHead>{t('groups.columns.updated')}</TableHead>
          <TableHead className="text-right">{t('groups.columns.actions')}</TableHead>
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
                t('groups.empty')
              )}
            </TableCell>
          </TableRow>
        ) : (
          rows.map((group) => (
            <TableRow key={group.id}>
              <TableCell>
                <div className="min-w-0">
                  <p className="truncate font-medium">{group.groupName}</p>
                  {group.isdefault === 1 ? (
                    <p className="text-xs text-muted-foreground">{t('groups.defaultGroup')}</p>
                  ) : null}
                </div>
              </TableCell>
              <TableCell className="font-mono text-xs">{group.groupCode || '—'}</TableCell>
              <TableCell>
                {group.category ? (
                  <Badge variant="outline">
                    {group.category === 'static' || group.category === 'dynamic'
                      ? t(`groups.category.${group.category}`)
                      : group.category}
                  </Badge>
                ) : (
                  <span className="text-muted-foreground">—</span>
                )}
              </TableCell>
              <TableCell className="max-w-xs truncate text-muted-foreground">
                {group.description || '—'}
              </TableCell>
              <TableCell>
                <Badge
                  variant="outline"
                  className={
                    group.status === STATUS_ACTIVE
                      ? 'border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
                      : 'border-transparent bg-muted text-muted-foreground'
                  }
                >
                  {group.status === STATUS_ACTIVE
                    ? t('groups.status.active')
                    : t('groups.status.disabled')}
                </Badge>
              </TableCell>
              <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                {formatDate(group.modifiedDate, locale)}
              </TableCell>
              <TableCell>
                <div className="flex justify-end gap-1">
                  <Button
                    type="button"
                    variant="ghost"
                    size="icon-sm"
                    aria-label={t('groups.manageMembers')}
                    onClick={() => onManageMembers(group)}
                  >
                    <UsersIcon className="size-4" />
                  </Button>
                  <Button
                    type="button"
                    variant="ghost"
                    size="icon-sm"
                    aria-label={t('groups.edit')}
                    onClick={() => onEdit(group)}
                  >
                    <PencilIcon className="size-4" />
                  </Button>
                  <Button
                    type="button"
                    variant="ghost"
                    size="icon-sm"
                    aria-label={t('groups.delete')}
                    className="text-destructive hover:text-destructive"
                    onClick={() => onDelete(group)}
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
