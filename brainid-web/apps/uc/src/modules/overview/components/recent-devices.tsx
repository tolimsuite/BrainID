import { Link } from '@tanstack/react-router';

import { ArrowRightIcon } from 'lucide-react';

import {
  Button,
  Card,
  CardAction,
  CardContent,
  CardDescription,
  CardHeader
} from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { formatDate } from '../../../utils/date';
import type { TrustedDevicePage } from '../../../utils/uc-api';
import { deviceName } from '../model';

type RecentDevicesProps = {
  devices: TrustedDevicePage | null;
};

export function RecentDevices({ devices }: RecentDevicesProps) {
  const { t, locale } = useI18n();

  return (
    <Card>
      <CardHeader>
        <h2 className="font-heading text-lg font-semibold">{t('overview.recentDevices')}</h2>
        <CardDescription>{t('overview.recentDevicesDescription')}</CardDescription>
        <CardAction>
          <Button type="button" variant="ghost" size="sm" render={<Link to="/devices" />}>
            {t('overview.viewAll')}
            <ArrowRightIcon className="size-4" aria-hidden />
          </Button>
        </CardAction>
      </CardHeader>
      <CardContent>
        {!devices ? (
          <p className="text-sm text-muted-foreground">{t('overview.devicesUnavailable')}</p>
        ) : devices.rows.length === 0 ? (
          <p className="text-sm text-muted-foreground">{t('overview.devicesEmpty')}</p>
        ) : (
          <ul className="divide-y divide-border">
            {devices.rows.map((device) => (
              <li
                key={device.id}
                className="flex items-center justify-between gap-3 py-2.5 first:pt-0 last:pb-0"
              >
                <div className="min-w-0">
                  <p className="truncate text-sm font-medium">{deviceName(device)}</p>
                  <p className="truncate text-xs text-muted-foreground">{device.platform || '—'}</p>
                </div>
                <div className="shrink-0 text-right">
                  <p className="text-xs text-muted-foreground">{t('overview.lastSeen')}</p>
                  <p className="text-xs text-muted-foreground">
                    {formatDate(device.lastSeen, locale)}
                  </p>
                </div>
              </li>
            ))}
          </ul>
        )}
      </CardContent>
    </Card>
  );
}
