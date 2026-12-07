import { KeyRoundIcon, MonitorSmartphoneIcon, ShieldCheckIcon, TicketIcon } from 'lucide-react';

import { Card, CardContent, CardDescription, CardHeader, StatusBadge } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import type { MfaStatus, PasskeyView, TrustedDevicePage, UcTokenPage } from '../../../utils/uc-api';

type SecuritySummaryProps = {
  mfa: MfaStatus | null;
  passkeys: PasskeyView[] | null;
  devices: TrustedDevicePage | null;
  tokens: UcTokenPage | null;
};

function StatValue({ value }: { value: number | null }) {
  const { t } = useI18n();

  if (value === null) {
    return <span className="text-sm text-muted-foreground">{t('overview.unavailable')}</span>;
  }

  return <span className="text-xl font-semibold tabular-nums">{value}</span>;
}

export function SecuritySummary({ mfa, passkeys, devices, tokens }: SecuritySummaryProps) {
  const { t } = useI18n();

  return (
    <Card>
      <CardHeader>
        <h2 className="font-heading text-lg font-semibold">{t('overview.security')}</h2>
        <CardDescription>{t('overview.securityDescription')}</CardDescription>
      </CardHeader>
      <CardContent>
        <dl className="grid gap-3 sm:grid-cols-2">
          <div className="rounded-lg border border-border p-4">
            <dt className="flex items-center gap-2 text-xs text-muted-foreground">
              <ShieldCheckIcon className="size-4 shrink-0" aria-hidden />
              {t('overview.mfa')}
            </dt>
            <dd className="mt-2">
              {mfa ? (
                <div role="status" aria-live="polite" className="space-y-1.5">
                  <StatusBadge tone={mfa.totpEnabled ? 'success' : 'neutral'}>
                    {mfa.totpEnabled ? t('overview.mfaEnabled') : t('overview.mfaDisabled')}
                  </StatusBadge>
                  <p className="text-xs text-muted-foreground">
                    {typeof mfa.recoveryRemaining === 'number'
                      ? t('overview.recoveryRemaining', { count: mfa.recoveryRemaining })
                      : t('overview.recoveryUnavailable')}
                  </p>
                </div>
              ) : (
                <span className="text-sm text-muted-foreground">{t('overview.unavailable')}</span>
              )}
            </dd>
          </div>
          <div className="rounded-lg border border-border p-4">
            <dt className="flex items-center gap-2 text-xs text-muted-foreground">
              <KeyRoundIcon className="size-4 shrink-0" aria-hidden />
              {t('overview.passkeys')}
            </dt>
            <dd className="mt-2">
              <StatValue value={passkeys ? passkeys.length : null} />
            </dd>
          </div>
          <div className="rounded-lg border border-border p-4">
            <dt className="flex items-center gap-2 text-xs text-muted-foreground">
              <MonitorSmartphoneIcon className="size-4 shrink-0" aria-hidden />
              {t('overview.trustedDevices')}
            </dt>
            <dd className="mt-2">
              <StatValue value={devices ? devices.total : null} />
            </dd>
          </div>
          <div className="rounded-lg border border-border p-4">
            <dt className="flex items-center gap-2 text-xs text-muted-foreground">
              <TicketIcon className="size-4 shrink-0" aria-hidden />
              {t('overview.accessTokens')}
            </dt>
            <dd className="mt-2">
              <StatValue value={tokens ? tokens.total : null} />
            </dd>
          </div>
        </dl>
      </CardContent>
    </Card>
  );
}
