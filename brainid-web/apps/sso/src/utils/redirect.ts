import { resolveRedirectUri } from '@brainid/authentication';

export function hasLoginRedirect(search: string): boolean {
  const params = new URLSearchParams(search);
  return params.has('redirect_uri') || params.has('redirect');
}

export function loginRedirectTarget(
  search: string,
  fallback: string,
  origin: string,
  allowedOrigins: readonly string[]
): string {
  const params = new URLSearchParams(search);
  const candidate = params.get('redirect_uri') ?? params.get('redirect');
  return resolveRedirectUri(candidate, allowedOrigins, fallback, origin);
}

export function allowedRedirectOrigins(): string[] {
  const configured = (import.meta.env.VITE_ALLOWED_REDIRECT_ORIGINS ?? '')
    .split(',')
    .map((origin) => origin.trim())
    .filter(Boolean);
  if (import.meta.env.DEV) {
    return Array.from(new Set([...configured, 'http://localhost:4200', 'http://localhost:4201']));
  }
  return configured;
}
