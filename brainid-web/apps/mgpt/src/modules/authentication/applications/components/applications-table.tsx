import { BlocksIcon, PencilIcon, Trash2Icon } from 'lucide-react';

import type { ApplicationDto } from '@brainid/api-client';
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
import { protocolLabel, STATUS_ACTIVE } from '../model';

type ApplicationsTableProps = {
  rows: ApplicationDto[];
  loading: boolean;
  failed: boolean;
  onRetry(): void;
  onEdit(application: ApplicationDto): void;
  onDelete(application: ApplicationDto): void;
};

export function ApplicationsTable({
  rows,
  loading,
  failed,
  onRetry,
  onEdit,
  onDelete
}: ApplicationsTableProps) {
  const { t, locale } = useI18n();

  return (
    <Table stickyLastColumn>
      <TableHeader>
        <TableRow>
          <TableHead>{t('applications.columns.application')}</TableHead>
          <TableHead>{t('applications.columns.category')}</TableHead>
          <TableHead>{t('applications.columns.protocol')}</TableHead>
          <TableHead>{t('applications.columns.loginUrl')}</TableHead>
          <TableHead>{t('applications.columns.status')}</TableHead>
          <TableHead>{t('applications.columns.updated')}</TableHead>
          <TableHead className="text-right">{t('applications.columns.actions')}</TableHead>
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
                t('applications.empty')
              )}
            </TableCell>
          </TableRow>
        ) : (
          rows.map((application) => (
            <TableRow key={application.id}>
              <TableCell>
                <div className="flex items-center gap-3">
                  {application.iconBase64 ? (
                    <img
                      src={
                        application.iconBase64.startsWith('data:')
                          ? application.iconBase64
                          : `data:image/png;base64,${application.iconBase64}`
                      }
                      alt=""
                      className="size-9 rounded-lg object-contain"
                    />
                  ) : (
                    <span className="grid size-9 shrink-0 place-items-center rounded-lg bg-brand-soft text-brand">
                      <BlocksIcon className="size-4" />
                    </span>
                  )}
                  <div className="min-w-0">
                    <p className="truncate font-medium">{application.appName}</p>
                    <p className="truncate text-xs text-muted-foreground">
                      {application.description || application.vendor || '—'}
                    </p>
                  </div>
                </div>
              </TableCell>
              <TableCell className="text-muted-foreground">{application.category || '—'}</TableCell>
              <TableCell>
                <Badge variant="outline" className="font-normal">
                  {protocolLabel(application.protocol, t)}
                </Badge>
              </TableCell>
              <TableCell className="max-w-xs truncate text-muted-foreground">
                {application.loginUrl || '—'}
              </TableCell>
              <TableCell>
                <Badge
                  variant="outline"
                  className={
                    application.status === STATUS_ACTIVE
                      ? 'border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
                      : 'border-transparent bg-muted text-muted-foreground'
                  }
                >
                  {application.status === STATUS_ACTIVE
                    ? t('applications.status.active')
                    : t('applications.status.disabled')}
                </Badge>
              </TableCell>
              <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                {formatDate(application.modifiedDate, locale)}
              </TableCell>
              <TableCell>
                <div className="flex justify-end gap-1">
                  <Button
                    type="button"
                    variant="ghost"
                    size="icon-sm"
                    aria-label={t('applications.edit')}
                    onClick={() => onEdit(application)}
                  >
                    <PencilIcon className="size-4" />
                  </Button>
                  <Button
                    type="button"
                    variant="ghost"
                    size="icon-sm"
                    aria-label={t('applications.delete')}
                    className="text-destructive hover:text-destructive"
                    onClick={() => onDelete(application)}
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
