import { GaugeIcon, PencilIcon, Trash2Icon } from 'lucide-react';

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
import type { SessionPolicyView } from '../../../../services/session-policies';
import { formatDate } from '../../../../utils/date';
import { durationLabel, STATUS_ACTIVE } from '../model';

interface SessionPolicyTableProps {
  rows: SessionPolicyView[];
  loading: boolean;
  failed: boolean;
  onRetry: () => void;
  onEdit: (policy: SessionPolicyView) => void;
  onDelete: (policy: SessionPolicyView) => void;
}

export function SessionPolicyTable({
  rows,
  loading,
  failed,
  onRetry,
  onEdit,
  onDelete
}: SessionPolicyTableProps) {
  const { t, locale } = useI18n();

  return (
    <Table stickyLastColumn>
      <TableHeader>
        <TableRow>
          <TableHead>{t('sessionPolicies.columns.maxConcurrent')}</TableHead>
          <TableHead>{t('sessionPolicies.columns.idleTimeout')}</TableHead>
          <TableHead>{t('sessionPolicies.columns.absoluteTimeout')}</TableHead>
          <TableHead>{t('sessionPolicies.columns.status')}</TableHead>
          <TableHead>{t('sessionPolicies.columns.updated')}</TableHead>
          <TableHead className="text-right">{t('sessionPolicies.columns.actions')}</TableHead>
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
                t('sessionPolicies.empty')
              )}
            </TableCell>
          </TableRow>
        ) : (
          rows.map((policy) => (
            <TableRow key={policy.id}>
              <TableCell>
                <span className="flex items-center gap-2 font-medium">
                  <GaugeIcon className="size-4 text-muted-foreground" />
                  {policy.maxConcurrent}
                </span>
              </TableCell>
              <TableCell className="text-muted-foreground">
                {durationLabel(policy.idleTimeoutSeconds, t)}
              </TableCell>
              <TableCell className="text-muted-foreground">
                {durationLabel(policy.absoluteTimeoutSeconds, t)}
              </TableCell>
              <TableCell>
                <StatusBadge tone={policy.status === STATUS_ACTIVE ? 'success' : 'neutral'}>
                  {policy.status === STATUS_ACTIVE
                    ? t('sessionPolicies.status.active')
                    : t('sessionPolicies.status.disabled')}
                </StatusBadge>
              </TableCell>
              <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                {formatDate(policy.modifiedDate ?? policy.createdDate, locale)}
              </TableCell>
              <TableCell>
                <div className="flex justify-end gap-1">
                  <Button
                    type="button"
                    variant="ghost"
                    size="icon-sm"
                    aria-label={t('sessionPolicies.edit')}
                    onClick={() => onEdit(policy)}
                  >
                    <PencilIcon className="size-4" />
                  </Button>
                  <Button
                    type="button"
                    variant="ghost"
                    size="icon-sm"
                    aria-label={t('sessionPolicies.delete')}
                    className="text-destructive hover:text-destructive"
                    onClick={() => onDelete(policy)}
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
