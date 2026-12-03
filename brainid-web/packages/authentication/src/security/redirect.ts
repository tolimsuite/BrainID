function defaultBaseUrl(): string {
  return typeof globalThis.location !== 'undefined'
    ? globalThis.location.origin
    : 'http://localhost';
}

export function isAllowedRedirectUri(
  candidate: string,
  allowedOrigins: readonly string[],
  baseUrl?: string
): boolean {
  try {
    const base = new URL(baseUrl ?? defaultBaseUrl());
    const url = new URL(candidate, base);
    if (url.protocol !== 'http:' && url.protocol !== 'https:') {
      return false;
    }
    return url.origin === base.origin || allowedOrigins.includes(url.origin);
  } catch {
    return false;
  }
}

export function resolveRedirectUri(
  candidate: string | null | undefined,
  allowedOrigins: readonly string[],
  fallback: string,
  baseUrl?: string
): string {
  if (!candidate || !isAllowedRedirectUri(candidate, allowedOrigins, baseUrl)) {
    return fallback;
  }
  const base = new URL(baseUrl ?? defaultBaseUrl());
  return new URL(candidate, base).toString();
}
