const DEV_UC_URL = 'http://localhost:4202';

export function userCenterUrl(): string {
  const configured = (import.meta.env.VITE_UC_URL ?? '').trim();
  const value = configured || (import.meta.env.DEV ? DEV_UC_URL : '');
  if (!value) {
    throw new Error('VITE_UC_URL is not configured');
  }
  return value;
}

export function buildUserCenterCallbackUrl(congress: string): string {
  const target = new URL('/login/callback', userCenterUrl());
  target.searchParams.set('congress', congress);
  return target.toString();
}
