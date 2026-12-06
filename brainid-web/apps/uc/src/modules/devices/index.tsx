import { useEffect, useState } from 'react';

import { ShieldOffIcon } from 'lucide-react';

import {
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
  TableRow,
  toast
} from '@brainid/share-ui';

import { ConfirmDialog } from '../../components/confirm-dialog';
import { UcShell } from '../../components/uc-shell';
import { useI18n } from '../../i18n';
import { formatDate } from '../../utils/date';
import { describeError } from '../../utils/errors';
import { ucApi, type TrustedDevice, type TrustedDevicePage } from '../../utils/uc-api';

export function DevicesPage() {
  const { t, locale } = useI18n();
  const [page, setPage] = useState<TrustedDevicePage | null>(null);
  const [loadFailed, setLoadFailed] = useState(false);
  const [loadNonce, setLoadNonce] = useState(0);
  const [revoking, setRevoking] = useState<TrustedDevice | null>(null);

  function deviceLabel(device: TrustedDevice): string {
    return device.name || device.deviceId || '—';
  }

  function trustBadge(device: TrustedDevice) {
    if (device.trustState === 'trusted') {
      return <StatusBadge tone="success">{t('devices.stateTrusted')}</StatusBadge>;
    }
    if (device.trustState === 'revoked') {
      return <StatusBadge tone="danger">{t('devices.stateRevoked')}</StatusBadge>;
    }
    return <StatusBadge tone="neutral">{t('devices.stateUntrusted')}</StatusBadge>;
  }

  async function load() {
    try {
      setLoadFailed(false);
      setPage(await ucApi.devices());
    } catch (error) {
      setLoadFailed(true);
      toast.error(describeError(error, t('devices.loadFailed')), { id: 'devices-load' });
    }
  }

  useEffect(() => {
    void load();
  }, [loadNonce, t]);

  async function revoke(device: TrustedDevice) {
    setRevoking(null);
    if (!device.id) {
      return;
    }
    try {
      await ucApi.revokeDevice(device.id);
      toast.success(t('devices.revoked'), { id: 'devices-revoke' });
      await load();
    } catch (error) {
      toast.error(describeError(error, t('devices.revokeFailed')), { id: 'devices-revoke' });
    }
  }

  return (
    <UcShell>
      <Card>
        <CardHeader>
          <h1 className="font-heading text-2xl font-semibold">{t('devices.title')}</h1>
          <CardDescription>{t('devices.description')}</CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          {loadFailed ? (
            <div
              role="alert"
              className="flex flex-col items-start gap-3 rounded-lg border border-destructive/30 bg-destructive/10 p-4 text-sm text-destructive sm:flex-row sm:items-center sm:justify-between"
            >
              <span>{t('devices.loadFailed')}</span>
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => setLoadNonce((value) => value + 1)}
              >
                {t('common.retry')}
              </Button>
            </div>
          ) : !page ? (
            <Skeleton className="h-24 w-full" />
          ) : page.rows.length === 0 ? (
            <p className="text-sm text-muted-foreground">{t('devices.empty')}</p>
          ) : (
            <>
              {page.total > page.rows.length ? (
                <p className="text-xs text-muted-foreground">
                  {t('devices.showing', { count: page.rows.length, total: page.total })}
                </p>
              ) : null}
              <Table>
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
                  {page.rows.map((device) => (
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
                      <TableCell>{trustBadge(device)}</TableCell>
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
                          aria-label={t('devices.revoke')}
                          onClick={() => setRevoking(device)}
                        >
                          <ShieldOffIcon className="size-4" />
                          {t('devices.revoke')}
                        </Button>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </>
          )}
        </CardContent>
      </Card>

      <ConfirmDialog
        open={revoking !== null}
        title={t('devices.revoke')}
        description={
          revoking ? t('devices.revokeConfirm', { name: deviceLabel(revoking) }) : undefined
        }
        confirmLabel={t('devices.revoke')}
        cancelLabel={t('common.cancel')}
        destructive
        onConfirm={() => revoking && void revoke(revoking)}
        onOpenChange={(open) => !open && setRevoking(null)}
      />
    </UcShell>
  );
}
