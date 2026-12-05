const DEV_PORTAL_URL = 'http://localhost:4202';

export function portalUrl(): string {
  const configured = (import.meta.env.VITE_PORTAL_URL ?? '').trim();
  const value = configured || (import.meta.env.DEV ? DEV_PORTAL_URL : '');
  if (!value) {
    throw new Error('VITE_PORTAL_URL is not configured');
  }
  return value;
}

export function buildPortalCallbackUrl(congress: string): string {
  const target = new URL('/login/callback', portalUrl());
  target.searchParams.set('congress', congress);
  return target.toString();
}
