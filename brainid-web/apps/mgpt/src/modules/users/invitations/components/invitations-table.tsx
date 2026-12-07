import { ChevronLeftIcon, ChevronRightIcon, RefreshCwIcon, Trash2Icon } from 'lucide-react';

import {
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
import type { Invitation } from '../../../../services/lifecycle';
import { formatDate } from '../../../../utils/date';

const PAGE_SIZES = [10, 20, 50];

type InvitationsTableProps = {
  rows: Invitation[];
  loading: boolean;
  failed: boolean;
  page: number;
  pageSize: number;
  total: number;
  totalPage: number;
  onRetry(): void;
  onRevoke(invitation: Invitation): void;
  onPrevious(): void;
  onNext(): void;
  onPageSizeChange(size: number): void;
};

export function InvitationsTable({
  rows,
  loading,
  failed,
  page,
  pageSize,
  total,
  totalPage,
  onRetry,
  onRevoke,
  onPrevious,
  onNext,
  onPageSizeChange
}: InvitationsTableProps) {
  const { t, locale } = useI18n();

  return (
    <>
      <Table stickyLastColumn>
        <TableHeader>
          <TableRow>
            <TableHead>{t('lifecycle.invitations.columns.email')}</TableHead>
            <TableHead>{t('lifecycle.invitations.columns.organization')}</TableHead>
            <TableHead>{t('common.status')}</TableHead>
            <TableHead>{t('lifecycle.invitations.columns.expires')}</TableHead>
            <TableHead>{t('lifecycle.invitations.columns.invitedBy')}</TableHead>
            <TableHead>{t('common.createdDate')}</TableHead>
            <TableHead className="text-right">{t('common.actions')}</TableHead>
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
                    <RefreshCwIcon className="size-3.5" />
                    {t('common.retry')}
                  </Button>
                ) : (
                  t('lifecycle.invitations.empty')
                )}
              </TableCell>
            </TableRow>
          ) : (
            rows.map((invitation) => (
              <TableRow key={invitation.id}>
                <TableCell className="font-medium">{invitation.email}</TableCell>
                <TableCell className="text-muted-foreground">
                  {invitation.orgName || invitation.orgId || '—'}
                </TableCell>
                <TableCell>
                  <StatusBadge
                    tone={
                      invitation.status === 'ACCEPTED'
                        ? 'success'
                        : invitation.status === 'PENDING'
                          ? 'warning'
                          : 'neutral'
                    }
                  >
                    {t(`lifecycle.invitations.status.${invitation.status.toLowerCase()}`)}
                  </StatusBadge>
                </TableCell>
                <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                  {formatDate(invitation.expires, locale)}
                </TableCell>
                <TableCell className="text-muted-foreground">
                  {invitation.invitedBy || '—'}
                </TableCell>
                <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                  {formatDate(invitation.createdDate, locale)}
                </TableCell>
                <TableCell>
                  <div className="flex justify-end">
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      className="text-destructive hover:text-destructive"
                      aria-label={t('lifecycle.invitations.revokeTitle')}
                      disabled={invitation.status !== 'PENDING'}
                      onClick={() => onRevoke(invitation)}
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
              if (value) {
                onPageSizeChange(Number(value));
              }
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
