export const PUBLIC_PATHS = ['/login', '/session-expired'];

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
  if (redirect && redirect.startsWith('/') && !redirect.startsWith('//')) {
    return redirect;
  }
  return '/';
}
