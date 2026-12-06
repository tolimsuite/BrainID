function defaultBaseUrl(): string {
  return typeof globalThis.location !== 'undefined'
    ? globalThis.location.origin
    : 'http://localhost';
}

const OAUTH_SELF_ROUTE_PREFIXES = ['/login', '/logout', '/error', '/passport/callback'];

export function isOAuthSelfRoutePath(pathname: string): boolean {
  return OAUTH_SELF_ROUTE_PREFIXES.some(
    (route) => pathname === route || pathname.startsWith(`${route}/`)
  );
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
    if (url.origin === base.origin && isOAuthSelfRoutePath(url.pathname)) {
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
