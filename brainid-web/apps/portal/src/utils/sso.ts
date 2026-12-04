const DEV_SSO_LOGIN_URL = 'http://localhost:4200/login';

export function buildSsoLoginUrl(): string | null {
  const configured = import.meta.env.VITE_SSO_LOGIN_URL;
  const base = configured ?? (import.meta.env.DEV ? DEV_SSO_LOGIN_URL : null);
  if (!base) {
    return null;
  }
  const url = new URL(base, window.location.origin);
  url.searchParams.set('redirect_uri', `${window.location.origin}/login/callback`);
  url.searchParams.set('handoff', 'congress');
  return url.toString();
}
