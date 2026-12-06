const DEV_UC_ORIGIN = 'http://localhost:4202';

export function ucOrigin(): string | null {
  const configured = (import.meta.env.VITE_UC_URL ?? '').trim();
  const value = configured || (import.meta.env.DEV ? DEV_UC_ORIGIN : '');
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

export function buildUcCallbackUrl(): string {
  const origin = ucOrigin();
  if (!origin) {
    throw new Error('VITE_UC_URL is not configured');
  }
  return `${origin}/login/callback`;
}

export function ucHomeUrl(): string {
  const origin = ucOrigin();
  if (!origin) {
    throw new Error('VITE_UC_URL is not configured');
  }
  return `${origin}/`;
}
