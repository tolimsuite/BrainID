export function buildLoginHref(redirectUri: string | undefined, origin: string): string {
  if (!redirectUri || redirectUri === origin) {
    return '/login';
  }
  return `/login?redirect_uri=${encodeURIComponent(redirectUri)}`;
}
