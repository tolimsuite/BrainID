import { LogOutIcon, ShieldOffIcon } from 'lucide-react';

import {
  Button,
  Card,
  CardAction,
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
import type { TrustedDevice, TrustedDevicePage } from '../../../utils/uc-api';
import { deviceLabel, trustMeta, type DeviceStateFilter } from '../model';
import { DevicesFilterBar } from './devices-filter-bar';

type DevicesCardProps = {
  data: TrustedDevicePage | null;
  loadFailed: boolean;
  page: number;
  totalPages: number;
  query: string;
  state: DeviceStateFilter;
  revokingAll: boolean;
  onQueryChange: (value: string) => void;
  onStateChange: (state: DeviceStateFilter) => void;
  onClearFilters: () => void;
  onPageChange: (page: number) => void;
  onRetry: () => void;
  onRevoke: (device: TrustedDevice) => void;
  onRevokeAll: () => void;
};

export function DevicesCard({
  data,
  loadFailed,
  page,
  totalPages,
  query,
  state,
  revokingAll,
  onQueryChange,
  onStateChange,
  onClearFilters,
  onPageChange,
  onRetry,
  onRevoke,
  onRevokeAll
}: DevicesCardProps) {
  const { t, locale } = useI18n();

  return (
    <Card>
      <CardHeader>
        <h1 className="font-heading text-2xl font-semibold">{t('devices.title')}</h1>
        <CardDescription>{t('devices.description')}</CardDescription>
        <CardAction>
          <Button
            type="button"
            variant="destructive-solid"
            size="sm"
            disabled={revokingAll}
            onClick={onRevokeAll}
          >
            <LogOutIcon className="size-4" aria-hidden />
            {t('devices.revokeAll')}
          </Button>
        </CardAction>
      </CardHeader>
      <CardContent className="space-y-4">
        <DevicesFilterBar
          query={query}
          state={state}
          onQueryChange={onQueryChange}
          onStateChange={onStateChange}
          onClear={onClearFilters}
        />
        {loadFailed ? (
          <div
            role="alert"
            className="flex flex-col items-start gap-3 rounded-lg border border-destructive/30 bg-destructive/10 p-4 text-sm text-destructive sm:flex-row sm:items-center sm:justify-between"
          >
            <span>{t('devices.loadFailed')}</span>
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
            {t('devices.empty')}
          </p>
        ) : (
          <>
            {data.total > data.rows.length ? (
              <p role="status" aria-live="polite" className="text-xs text-muted-foreground">
                {t('devices.showing', { count: data.rows.length, total: data.total })}
              </p>
            ) : null}
            <Table aria-label={t('devices.title')}>
              <TableHeader>
                <TableRow>
                  <TableHead>{t('devices.name')}</TableHead>
                  <TableHead>{t('devices.platform')}</TableHead>
                  <TableHead>{t('devices.trustState')}</TableHead>
                  <TableHead>{t('devices.lastSeen')}</TableHead>
                  <TableHead>{t('devices.createdAt')}</TableHead>
                  <TableHead className="text-right">{t('devices.actions')}</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {data.rows.map((device) => {
                  const trust = trustMeta(device.trustState);
                  return (
                    <TableRow key={device.id}>
                      <TableCell>
                        <p className="font-medium">{deviceLabel(device)}</p>
                        <p className="text-xs break-all text-muted-foreground">
                          {device.deviceId ?? '—'}
                        </p>
                      </TableCell>
                      <TableCell className="text-muted-foreground">
                        {device.platform || '—'}
                      </TableCell>
                      <TableCell>
                        <StatusBadge tone={trust.tone}>{t(trust.labelKey)}</StatusBadge>
                      </TableCell>
                      <TableCell className="text-xs text-muted-foreground">
                        {formatDate(device.lastSeen, locale)}
                      </TableCell>
                      <TableCell className="text-xs text-muted-foreground">
                        {formatDate(device.createdDate, locale)}
                      </TableCell>
                      <TableCell className="text-right">
                        <Button
                          type="button"
                          variant="ghost"
                          size="sm"
                          className="text-destructive hover:text-destructive"
                          disabled={device.trustState !== 'trusted'}
                          aria-label={`${t('devices.revoke')} ${deviceLabel(device)}`}
                          onClick={() => onRevoke(device)}
                        >
                          <ShieldOffIcon className="size-4" aria-hidden />
                          {t('devices.revoke')}
                        </Button>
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
