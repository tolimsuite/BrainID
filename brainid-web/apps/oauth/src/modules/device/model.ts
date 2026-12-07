export type DecisionChoice = 'APPROVED' | 'DENIED';
type ResultTone = 'success' | 'danger' | 'muted';

export const TONE_CLASS: Record<ResultTone, string> = {
  success: 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400',
  danger: 'bg-destructive/10 text-destructive',
  muted: 'bg-muted text-muted-foreground'
};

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
