import {
  ChevronLeftIcon,
  ChevronRightIcon,
  CirclePlayIcon,
  EyeIcon,
  RotateCcwIcon,
  SquareIcon
} from 'lucide-react';

import {
  Badge,
  Button,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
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
import { formatDate } from '../../../../utils/date';
import type { MigrationJobView } from '../../../../services/migrations';
import {
  PAGE_SIZES,
  STATUS_FAILED,
  STATUS_PENDING,
  STATUS_RUNNING,
  statusTone,
  summaryCounts
} from '../model';

type MigrationsTableProps = {
  rows: MigrationJobView[];
  loading: boolean;
  failed: boolean;
  page: number;
  pageSize: number;
  total: number;
  totalPage: number;
  actionJobId: string | null;
  onView(job: MigrationJobView): void;
  onStart(job: MigrationJobView): void;
  onRetry(job: MigrationJobView): void;
  onCancel(job: MigrationJobView): void;
  onReload(): void;
  onPrevious(): void;
  onNext(): void;
  onPageSizeChange(size: number): void;
};

export function MigrationsTable({
  rows,
  loading,
  failed,
  page,
  pageSize,
  total,
  totalPage,
  actionJobId,
  onView,
  onStart,
  onRetry,
  onCancel,
  onReload,
  onPrevious,
  onNext,
  onPageSizeChange
}: MigrationsTableProps) {
  const { t, locale } = useI18n();

  return (
    <>
      <Table stickyLastColumn>
        <TableHeader>
          <TableRow>
            <TableHead>{t('migrations.columns.name')}</TableHead>
            <TableHead>{t('migrations.columns.sourceType')}</TableHead>
            <TableHead>{t('migrations.columns.status')}</TableHead>
            <TableHead>{t('migrations.columns.summary')}</TableHead>
            <TableHead>{t('migrations.columns.createdDate')}</TableHead>
            <TableHead>{t('migrations.columns.completedDate')}</TableHead>
            <TableHead className="text-right">{t('migrations.columns.actions')}</TableHead>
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
                  <Button type="button" variant="outline" size="sm" onClick={onReload}>
                    {t('common.retry')}
                  </Button>
                ) : (
                  t('migrations.empty')
                )}
              </TableCell>
            </TableRow>
          ) : (
            rows.map((job) => (
              <TableRow key={job.id}>
                <TableCell>
                  <p className="truncate font-medium">{job.name}</p>
                  {job.summary?.dryRun ? (
                    <p className="text-xs text-muted-foreground">{t('migrations.dryRunBadge')}</p>
                  ) : null}
                </TableCell>
                <TableCell>
                  <Badge variant="outline">{job.sourceType}</Badge>
                </TableCell>
                <TableCell>
                  <StatusBadge tone={statusTone(job.status)}>
                    {t(`migrations.status.${job.status.toLowerCase()}`)}
                  </StatusBadge>
                </TableCell>
                <TableCell className="text-muted-foreground">
                  {summaryCounts(job.summary)}
                </TableCell>
                <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                  {formatDate(job.createdDate, locale)}
                </TableCell>
                <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                  {formatDate(job.completedDate, locale)}
                </TableCell>
                <TableCell>
                  <div className="flex justify-end gap-1">
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label={t('migrations.actions.view')}
                      onClick={() => onView(job)}
                    >
                      <EyeIcon className="size-4" />
                    </Button>
                    {job.status === STATUS_PENDING ? (
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('migrations.actions.start')}
                        disabled={actionJobId === job.id}
                        onClick={() => onStart(job)}
                      >
                        <CirclePlayIcon className="size-4" />
                      </Button>
                    ) : null}
                    {job.status === STATUS_FAILED ? (
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('migrations.actions.retry')}
                        disabled={actionJobId === job.id}
                        onClick={() => onRetry(job)}
                      >
                        <RotateCcwIcon className="size-4" />
                      </Button>
                    ) : null}
                    {job.status === STATUS_PENDING || job.status === STATUS_RUNNING ? (
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('migrations.actions.cancel')}
                        className="text-destructive hover:text-destructive"
                        onClick={() => onCancel(job)}
                      >
                        <SquareIcon className="size-4" />
                      </Button>
                    ) : null}
                  </div>
                </TableCell>
              </TableRow>
            ))
          )}
        </TableBody>
      </Table>

      <div className="flex flex-wrap items-center justify-between gap-3 border-t bg-muted/20 px-3 py-2">
        <p className="text-xs text-muted-foreground">
          {t('migrations.pagination.summary', {
            page,
            totalPage: Math.max(totalPage, 1),
            total
          })}
        </p>
        <div className="flex items-center gap-2">
          <span className="text-xs text-muted-foreground">
            {t('migrations.pagination.pageSize')}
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
            {t('migrations.pagination.previous')}
          </Button>
          <Button
            type="button"
            variant="outline"
            size="sm"
            disabled={page >= Math.max(totalPage, 1) || loading}
            onClick={onNext}
          >
            {t('migrations.pagination.next')}
            <ChevronRightIcon className="size-3.5" />
          </Button>
        </div>
      </div>
    </>
  );
}
