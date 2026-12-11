import { sanitizeRedirectPath } from '@brainid/site-utils';

export const RESET_PASSWORD_PATH = '/reset-password';

export const PUBLIC_PATHS = ['/login', '/session-expired', RESET_PASSWORD_PATH];

export function isPublicPath(pathname: string): boolean {
  return PUBLIC_PATHS.includes(pathname);
}

export function buildLoginPath(pathname: string, search: string): string | null {
  if (isPublicPath(pathname)) {
    return null;
  }
  return `/login?redirect=${encodeURIComponent(`${pathname}${search}`)}`;
}

export function resolveLoginTarget(redirectUri?: string, redirect?: string): string {
  if (redirectUri) {
    return redirectUri;
  }
  return sanitizeRedirectPath(redirect) ?? '/';
}
