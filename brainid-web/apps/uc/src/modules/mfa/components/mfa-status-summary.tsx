import { StatusBadge } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import type { MfaStatus } from '../../../utils/uc-api';

export function MfaStatusSummary({ status }: { status: MfaStatus }) {
  const { t } = useI18n();

  return (
    <div role="status" aria-live="polite" className="flex flex-wrap items-center gap-3">
      <StatusBadge tone={status.totpEnabled ? 'success' : 'neutral'}>
        {status.totpEnabled ? t('mfa.enabled') : t('mfa.disabled')}
      </StatusBadge>
      <span className="text-sm text-muted-foreground">
        {t('mfa.statusLine', {
          issuer: status.issuer,
          digits: status.digits,
          period: status.period
        })}
      </span>
    </div>
  );
}
