export type DecisionChoice = 'APPROVED' | 'DENIED';
type ResultTone = 'success' | 'danger' | 'muted';

export function resultCopy(
  status: string,
  t: (key: string) => string
): { title: string; hint: string; tone: ResultTone } {
  switch (status) {
    case 'APPROVED':
      return {
        title: t('device.resultApprovedTitle'),
        hint: t('device.resultApprovedHint'),
        tone: 'success'
      };
    case 'DENIED':
      return {
        title: t('device.resultDeniedTitle'),
        hint: t('device.resultDeniedHint'),
        tone: 'danger'
      };
    case 'EXPIRED':
      return {
        title: t('device.resultExpiredTitle'),
        hint: t('device.resultExpiredHint'),
        tone: 'danger'
      };
    default:
      return {
        title: t('device.resultConsumedTitle'),
        hint: t('device.resultConsumedHint'),
        tone: 'muted'
      };
  }
}
