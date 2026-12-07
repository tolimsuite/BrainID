import {
  ChevronDownIcon,
  ChevronLeftIcon,
  ChevronRightIcon,
  PencilIcon,
  Trash2Icon
} from 'lucide-react';

import type { OrganizationView } from '@brainid/api-client';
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

type OrganizationsTableProps = {
  rows: OrganizationView[];
  rowsByParent: Map<string, OrganizationView[]>;
  depthByOrgId: Map<string, number>;
  collapsedKeys: Set<string>;
  loading: boolean;
  failed: boolean;
  page: number;
  pageSize: number;
  total: number;
  totalPage: number;
  onToggleCollapsed(id: string): void;
  onEdit(organization: OrganizationView): void;
  onDelete(organization: OrganizationView): void;
  onRetry(): void;
  onPrevious(): void;
  onNext(): void;
  onPageSizeChange(size: number): void;
};

export function OrganizationsTable({
  rows,
  rowsByParent,
  depthByOrgId,
  collapsedKeys,
  loading,
  failed,
  page,
  pageSize,
  total,
  totalPage,
  onToggleCollapsed,
  onEdit,
  onDelete,
  onRetry,
  onPrevious,
  onNext,
  onPageSizeChange
}: OrganizationsTableProps) {
  const { t, locale } = useI18n();

  return (
    <>
      <Table stickyLastColumn>
        <TableHeader>
          <TableRow>
            <TableHead>{t('organizations.columns.name')}</TableHead>
            <TableHead>{t('organizations.columns.code')}</TableHead>
            <TableHead>{t('organizations.columns.parent')}</TableHead>
            <TableHead>{t('organizations.columns.type')}</TableHead>
            <TableHead>{t('organizations.columns.status')}</TableHead>
            <TableHead className="text-right">{t('organizations.columns.sort')}</TableHead>
            <TableHead>{t('organizations.columns.updated')}</TableHead>
            <TableHead className="text-right">{t('organizations.columns.actions')}</TableHead>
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
                  t('organizations.empty')
                )}
              </TableCell>
            </TableRow>
          ) : (
            rows.map((organization) => {
              const hasChildren = organization.id
                ? (rowsByParent.get(organization.id)?.length ?? 0) > 0
                : false;
              const isCollapsed = organization.id ? collapsedKeys.has(organization.id) : false;
              const depth = organization.id ? (depthByOrgId.get(organization.id) ?? 0) : 0;
              return (
                <TableRow key={organization.id}>
                  <TableCell>
                    <div
                      className="flex items-center gap-1"
                      style={{ paddingLeft: `${depth * 1.25}rem` }}
                    >
                      {hasChildren ? (
                        <Button
                          type="button"
                          variant="ghost"
                          size="icon-xs"
                          aria-label={
                            isCollapsed ? t('organizations.expand') : t('organizations.collapse')
                          }
                          onClick={() => organization.id && onToggleCollapsed(organization.id)}
                        >
                          {isCollapsed ? (
                            <ChevronRightIcon className="size-3.5" />
                          ) : (
                            <ChevronDownIcon className="size-3.5" />
                          )}
                        </Button>
                      ) : (
                        <span className="size-6 shrink-0" />
                      )}
                      <div className="min-w-0">
                        <p className="truncate font-medium">{organization.orgName}</p>
                        {organization.fullName ? (
                          <p className="truncate text-xs text-muted-foreground">
                            {organization.fullName}
                          </p>
                        ) : null}
                      </div>
                    </div>
                  </TableCell>
                  <TableCell className="font-mono text-xs">{organization.orgCode}</TableCell>
                  <TableCell className="text-muted-foreground">
                    {organization.parentName || '—'}
                  </TableCell>
                  <TableCell className="text-muted-foreground">
                    {organization.type || '—'}
                  </TableCell>
                  <TableCell>
                    <Badge
                      variant="outline"
                      className={
                        organization.status === STATUS_ACTIVE
                          ? 'border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
                          : 'border-transparent bg-muted text-muted-foreground'
                      }
                    >
                      {organization.status === STATUS_ACTIVE
                        ? t('organizations.status.active')
                        : t('organizations.status.disabled')}
                    </Badge>
                  </TableCell>
                  <TableCell className="text-right tabular-nums">
                    {organization.sortIndex ?? 0}
                  </TableCell>
                  <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                    {formatDate(organization.modifiedDate, locale)}
                  </TableCell>
                  <TableCell>
                    <div className="flex justify-end gap-1">
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('organizations.edit')}
                        onClick={() => onEdit(organization)}
                      >
                        <PencilIcon className="size-4" />
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-sm"
                        aria-label={t('organizations.delete')}
                        title={
                          organization.isPrimary === 1
                            ? t('organizations.rootDeleteHint')
                            : t('organizations.delete')
                        }
                        className="text-destructive hover:text-destructive"
                        disabled={organization.isPrimary === 1}
                        onClick={() => onDelete(organization)}
                      >
                        <Trash2Icon className="size-4" />
                      </Button>
                    </div>
                  </TableCell>
                </TableRow>
              );
            })
          )}
        </TableBody>
      </Table>

      <div className="flex flex-wrap items-center justify-between gap-3 border-t bg-muted/20 px-3 py-2">
        <p className="text-xs text-muted-foreground">
          {t('organizations.pagination.summary', {
            page,
            totalPage: Math.max(totalPage, 1),
            total
          })}
        </p>
        <div className="flex items-center gap-2">
          <span className="text-xs text-muted-foreground">
            {t('organizations.pagination.pageSize')}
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
            {t('organizations.pagination.previous')}
          </Button>
          <Button
            type="button"
            variant="outline"
            size="sm"
            disabled={page >= Math.max(totalPage, 1) || loading}
            onClick={onNext}
          >
            {t('organizations.pagination.next')}
            <ChevronRightIcon className="size-3.5" />
          </Button>
        </div>
      </div>
    </>
  );
}
