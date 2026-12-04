import { formatDate as formatDateValue } from '@brainid/i18n';

export function formatDate(value: string | undefined, locale: string): string {
  return formatDateValue(locale === 'en' ? 'en-US' : 'zh-CN', value, {
    dateStyle: 'medium',
    timeStyle: 'short'
  });
}
