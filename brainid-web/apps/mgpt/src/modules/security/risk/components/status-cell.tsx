import { StatusBadge } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { RISK_STATUS_ACTIVE } from '../model';

export function StatusCell({ status }: { status: number }) {
  const { t } = useI18n();

  return (
    <StatusBadge tone={status === RISK_STATUS_ACTIVE ? 'success' : 'neutral'}>
      {status === RISK_STATUS_ACTIVE ? t('risk.status.active') : t('risk.status.disabled')}
    </StatusBadge>
  );
}
