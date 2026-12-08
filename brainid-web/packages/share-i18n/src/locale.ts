const LOCALE_STORAGE_KEY = 'brainid.locale';

export function readStoredLocale(): string | null {
  try {
    return window.localStorage.getItem(LOCALE_STORAGE_KEY);
  } catch {
    return null;
  }
}

export function persistLocale(locale: string): void {
  try {
    window.localStorage.setItem(LOCALE_STORAGE_KEY, locale);
  } catch {
    return;
  }
}

export function applyDocumentLang(locale: string): void {
  if (typeof document !== 'undefined') {
    document.documentElement.lang = locale;
  }
}

export function detectSystemLocale(
  supportedLocales: readonly string[],
  fallback: string
): string {
  if (typeof navigator === 'undefined' || supportedLocales.length === 0) {
    return fallback;
  }
  const candidates =
    navigator.languages && navigator.languages.length > 0
      ? navigator.languages
      : [navigator.language];
  for (const candidate of candidates) {
    if (!candidate) {
      continue;
    }
    const normalized = candidate.toLowerCase();
    const exact = supportedLocales.find((locale) => locale.toLowerCase() === normalized);
    if (exact) {
      return exact;
    }
    const primary = normalized.split('-')[0];
    const primaryMatch = supportedLocales.find(
      (locale) => locale.toLowerCase().split('-')[0] === primary
    );
    if (primaryMatch) {
      return primaryMatch;
    }
  }
  return fallback;
}

export function resolveInitialLocale(
  supportedLocales: readonly string[],
  fallback: string
): string {
  const stored = readStoredLocale();
  if (stored && supportedLocales.includes(stored)) {
    return stored;
  }
  return detectSystemLocale(supportedLocales, fallback);
}
