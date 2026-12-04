import type { Locale } from './types';

export function formatNumber(
  locale: Locale,
  value: number,
  options?: Intl.NumberFormatOptions
): string {
  return new Intl.NumberFormat(locale, options).format(value);
}

function normalizeDate(value: string): string {
  return value.includes('T') ? value : value.replace(' ', 'T');
}

export function formatDate(
  locale: Locale,
  value: Date | number | string | null | undefined,
  options?: Intl.DateTimeFormatOptions
): string {
  if (value === null || value === undefined || value === '') {
    return '—';
  }
  const date = typeof value === 'string' ? new Date(normalizeDate(value)) : new Date(value);
  if (Number.isNaN(date.getTime())) {
    return typeof value === 'string' ? value : '—';
  }
  return new Intl.DateTimeFormat(locale, options).format(date);
}
