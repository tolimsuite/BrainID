import type { CrudFieldOption } from '../../../components/crud-page';

export const RISK_STATUS_ACTIVE = 1;

export const RISK_STATUS_DISABLED = 0;

export function riskStatusOptions(t: (key: string) => string): CrudFieldOption[] {
  return [
    { value: String(RISK_STATUS_ACTIVE), label: t('risk.status.active') },
    { value: String(RISK_STATUS_DISABLED), label: t('risk.status.disabled') }
  ];
}
