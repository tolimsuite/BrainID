const DEV_PORTAL_ORIGIN = 'http://localhost:4202';

export function portalOrigin(): string | null {
  const configured = (import.meta.env.VITE_PORTAL_URL ?? '').trim();
  const value = configured || (import.meta.env.DEV ? DEV_PORTAL_ORIGIN : '');
  if (!value) {
    return null;
  }
  try {
    const url = new URL(value);
    return url.protocol === 'http:' || url.protocol === 'https:' ? url.origin : null;
  } catch {
    return null;
  }
}

export function buildPortalCallbackUrl(): string {
  const origin = portalOrigin();
  if (!origin) {
    throw new Error('VITE_PORTAL_URL is not configured');
  }
  return `${origin}/login/callback`;
}

export function portalHomeUrl(): string {
  const origin = portalOrigin();
  if (!origin) {
    throw new Error('VITE_PORTAL_URL is not configured');
  }
  return `${origin}/`;
}
