const formatterCache = new Map<string, Intl.DateTimeFormat>();

function formatter(locale: string): Intl.DateTimeFormat {
  const cached = formatterCache.get(locale);
  if (cached) {
    return cached;
  }
  const next = new Intl.DateTimeFormat(locale, { dateStyle: 'medium', timeStyle: 'short' });
  formatterCache.set(locale, next);
  return next;
}

export function formatExpiry(value: string | undefined, locale: string): string {
  if (!value) {
    return '';
  }
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return '';
  }
  return formatter(locale).format(date);
}
