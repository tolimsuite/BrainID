import { PencilIcon, TagIcon, Trash2Icon } from 'lucide-react';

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

import { useI18n } from '../../../../i18n';
import type { UserTagView } from '../../../../services/user-tags';
import { formatDate } from '../../../../utils/date';
import { STATUS_ACTIVE } from '../model';

interface UserTagTableProps {
  rows: UserTagView[];
  loading: boolean;
  failed: boolean;
  onRetry: () => void;
  onEdit: (tag: UserTagView) => void;
  onDelete: (tag: UserTagView) => void;
}

export function UserTagTable({
  rows,
  loading,
  failed,
  onRetry,
  onEdit,
  onDelete
}: UserTagTableProps) {
  const { t, locale } = useI18n();

  return (
    <Table stickyLastColumn>
      <TableHeader>
        <TableRow>
          <TableHead>{t('tags.columns.name')}</TableHead>
          <TableHead>{t('tags.columns.status')}</TableHead>
          <TableHead>{t('tags.columns.createdBy')}</TableHead>
          <TableHead>{t('tags.columns.createdDate')}</TableHead>
          <TableHead className="text-right">{t('tags.columns.actions')}</TableHead>
        </TableRow>
      </TableHeader>
      <TableBody>
        {loading ? (
          Array.from({ length: 5 }).map((_, index) => (
            <TableRow key={`skeleton-${index}`}>
              <TableCell colSpan={5}>
                <Skeleton className="h-5 w-full" />
              </TableCell>
            </TableRow>
          ))
        ) : rows.length === 0 ? (
          <TableRow>
            <TableCell colSpan={5} className="py-10 text-center text-sm text-muted-foreground">
              {failed ? (
                <Button type="button" variant="outline" size="sm" onClick={onRetry}>
                  {t('common.retry')}
                </Button>
              ) : (
                t('tags.empty')
              )}
            </TableCell>
          </TableRow>
        ) : (
          rows.map((tag) => (
            <TableRow key={tag.id}>
              <TableCell>
                <div className="flex min-w-0 items-center gap-2">
                  <span
                    aria-hidden="true"
                    className="size-2.5 shrink-0 rounded-full bg-muted-foreground/30"
                    style={tag.color ? { backgroundColor: tag.color } : undefined}
                  />
                  <span className="flex items-center gap-1.5 truncate font-medium">
                    <TagIcon className="size-3.5 text-muted-foreground" />
                    {tag.name}
                  </span>
                </div>
              </TableCell>
              <TableCell>
                <StatusBadge tone={tag.status === STATUS_ACTIVE ? 'success' : 'neutral'}>
                  {tag.status === STATUS_ACTIVE
                    ? t('tags.status.active')
                    : t('tags.status.disabled')}
                </StatusBadge>
              </TableCell>
              <TableCell className="text-muted-foreground">{tag.createdBy || '—'}</TableCell>
              <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                {formatDate(tag.createdDate, locale)}
              </TableCell>
              <TableCell>
                <div className="flex justify-end gap-1">
                  <Button
                    type="button"
                    variant="ghost"
                    size="icon-sm"
                    aria-label={t('tags.edit')}
                    onClick={() => onEdit(tag)}
                  >
                    <PencilIcon className="size-4" />
                  </Button>
                  <Button
                    type="button"
                    variant="ghost"
                    size="icon-sm"
                    aria-label={t('tags.delete')}
                    className="text-destructive hover:text-destructive"
                    onClick={() => onDelete(tag)}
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
