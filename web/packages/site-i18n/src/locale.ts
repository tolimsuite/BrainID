export const LOCALE_COOKIE_NAME = 'Locale-x122avmn';

const LOCALE_STORAGE_KEY = LOCALE_COOKIE_NAME;
const ONE_YEAR_SECONDS = 31_536_000;

export function matchSupportedLocale(
  candidates: readonly string[],
  supportedLocales: readonly string[],
  fallback: string
): string {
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

export function readStoredLocale(): string | null {
  if (typeof window === 'undefined') {
    return null;
  }
  try {
    return (
      window.localStorage.getItem(LOCALE_STORAGE_KEY) ??
      window.localStorage.getItem('BRAINID-locale') ??
      window.localStorage.getItem('brainid.locale')
    );
  } catch {
    return null;
  }
}

export function persistLocale(locale: string): void {
  if (typeof window === 'undefined') {
    return;
  }
  try {
    window.localStorage.setItem(LOCALE_STORAGE_KEY, locale);
    window.localStorage.removeItem('BRAINID-locale');
    window.localStorage.removeItem('brainid.locale');
  } catch {
    // Private or embedded contexts may deny storage; the cookie still reaches the server.
  }
  if (typeof document !== 'undefined') {
    const secure = window.location.protocol === 'https:' ? '; secure' : '';
    document.cookie = `${LOCALE_COOKIE_NAME}=${encodeURIComponent(locale)}; path=/; max-age=${ONE_YEAR_SECONDS}; samesite=lax${secure}`;
  }
}

function readCookieLocale(): string | null {
  if (typeof document === 'undefined') {
    return null;
  }
  const prefix = `${LOCALE_COOKIE_NAME}=`;
  for (const entry of document.cookie.split(';')) {
    const cookie = entry.trim();
    if (!cookie.startsWith(prefix)) {
      continue;
    }
    try {
      return decodeURIComponent(cookie.slice(prefix.length));
    } catch {
      return null;
    }
  }
  return null;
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
  return matchSupportedLocale(candidates, supportedLocales, fallback);
}

export function resolveInitialLocale(
  supportedLocales: readonly string[],
  fallback: string
): string {
  // The cookie is shared with server rendering, so it wins over client-only storage.
  const cookie = readCookieLocale();
  if (cookie && supportedLocales.includes(cookie)) {
    return cookie;
  }
  const stored = readStoredLocale();
  if (stored && supportedLocales.includes(stored)) {
    return stored;
  }
  return detectSystemLocale(supportedLocales, fallback);
}
