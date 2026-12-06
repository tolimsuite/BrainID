const DEV_OAUTH_LOGIN_URL = 'http://localhost:4200/login';

function oauthLoginUrl(): URL | null {
  const configured = import.meta.env.VITE_OAUTH_LOGIN_URL;
  const base = configured ?? (import.meta.env.DEV ? DEV_OAUTH_LOGIN_URL : null);
  return base ? new URL(base, window.location.origin) : null;
}

export function buildOAuthLoginUrl(): string | null {
  const url = oauthLoginUrl();
  if (!url) {
    return null;
  }
  url.searchParams.set('redirect_uri', `${window.location.origin}/login/callback`);
  url.searchParams.set('handoff', 'congress');
  url.searchParams.set('audience', 'UC');
  return url.toString();
}

export function buildOAuthLogoutUrl(): string | null {
  const url = oauthLoginUrl();
  if (!url) {
    return null;
  }
  const logoutPath = url.pathname.replace(/\/login\/?$/, '/logout');
  url.pathname = logoutPath === url.pathname ? '/logout' : logoutPath;
  url.search = '';
  url.hash = '';
  return url.toString();
}

export function buildForgotPasswordUrl(): string | null {
  const url = oauthLoginUrl();
  if (!url) {
    return null;
  }
  return `${url.origin}/forgot-password`;
}

export function oauthApiBaseUrl(): string {
  const url = oauthLoginUrl();
  if (!url) {
    throw new Error('VITE_OAUTH_LOGIN_URL is not configured');
  }
  return url.origin;
}