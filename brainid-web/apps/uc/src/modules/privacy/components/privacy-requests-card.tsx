import {
  Badge,
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  Skeleton,
  StatusBadge,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow
} from '@brainid/share-ui';

import { Pagination } from '../../../components/pagination';
import { useI18n } from '../../../i18n';
import { formatDate } from '../../../utils/date';
import type { PrivacyRequestPage } from '../../../utils/uc-api';
import {
  requestStatusMeta,
  requestTypeKey,
  type PrivacyStatusFilter,
  type PrivacyTypeFilter
} from '../model';
import { PrivacyFilterBar } from './privacy-filter-bar';

type PrivacyRequestsCardProps = {
  data: PrivacyRequestPage | null;
  loadFailed: boolean;
  page: number;
  totalPages: number;
  type: PrivacyTypeFilter;
  status: PrivacyStatusFilter;
  onTypeChange: (type: PrivacyTypeFilter) => void;
  onStatusChange: (status: PrivacyStatusFilter) => void;
  onClearFilters: () => void;
  onPageChange: (page: number) => void;
  onRetry: () => void;
};

export function PrivacyRequestsCard({
  data,
  loadFailed,
  page,
  totalPages,
  type,
  status,
  onTypeChange,
  onStatusChange,
  onClearFilters,
  onPageChange,
  onRetry
}: PrivacyRequestsCardProps) {
  const { t, locale } = useI18n();

  return (
    <Card>
      <CardHeader>
        <h2 className="font-heading text-xl font-semibold">{t('privacy.requests')}</h2>
        <CardDescription>{t('privacy.requestsDescription')}</CardDescription>
      </CardHeader>
      <CardContent className="space-y-4">
        <PrivacyFilterBar
          type={type}
          status={status}
          onTypeChange={onTypeChange}
          onStatusChange={onStatusChange}
          onClear={onClearFilters}
        />
        {loadFailed ? (
          <div
            role="alert"
            className="flex flex-col items-start gap-3 rounded-lg border border-destructive/30 bg-destructive/10 p-4 text-sm text-destructive sm:flex-row sm:items-center sm:justify-between"
          >
            <span>{t('privacy.loadFailed')}</span>
            <Button type="button" variant="outline" size="sm" onClick={onRetry}>
              {t('common.retry')}
            </Button>
          </div>
        ) : !data ? (
          <Skeleton
            className="h-24 w-full"
            role="status"
            aria-live="polite"
            aria-label={t('common.loading')}
          />
        ) : data.rows.length === 0 ? (
          <p role="status" aria-live="polite" className="text-sm text-muted-foreground">
            {t('privacy.empty')}
          </p>
        ) : (
          <>
            <Table aria-label={t('privacy.requests')}>
              <TableHeader>
                <TableRow>
                  <TableHead>{t('privacy.type')}</TableHead>
                  <TableHead>{t('privacy.status')}</TableHead>
                  <TableHead>{t('privacy.requestedDate')}</TableHead>
                  <TableHead>{t('privacy.completedDate')}</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {data.rows.map((request) => {
                  const status = requestStatusMeta(request.status);
                  return (
                    <TableRow key={request.id}>
                      <TableCell>
                        <Badge variant="secondary">{t(requestTypeKey(request))}</Badge>
                      </TableCell>
                      <TableCell>
                        <StatusBadge tone={status.tone}>{t(status.labelKey)}</StatusBadge>
                      </TableCell>
                      <TableCell className="text-xs text-muted-foreground">
                        {formatDate(request.requestedDate, locale)}
                      </TableCell>
                      <TableCell className="text-xs text-muted-foreground">
                        {formatDate(request.completedDate, locale)}
                      </TableCell>
                    </TableRow>
                  );
                })}
              </TableBody>
            </Table>
            <Pagination page={page} totalPages={totalPages} onPageChange={onPageChange} />
          </>
        )}
      </CardContent>
    </Card>
  );
}
